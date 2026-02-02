package mows.board.game.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import mows.board.game.dto.AchievementDto;
import mows.board.game.entity.Achievement;
import mows.board.game.entity.Reward;
import mows.board.game.entity.User;
import mows.board.game.entity.UserAccountStat;
import mows.board.game.entity.UserAchievement;
import mows.board.game.entity.UserAsset;
import mows.board.game.repository.AchievementRepository;
import mows.board.game.repository.UserAccountStatRepository;
import mows.board.game.repository.UserAchievementRepository;
import mows.board.game.repository.UserAssetRepository;
import mows.board.game.repository.UserRepository;
import mows.board.game.type.AchievementCode;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AchievementService {

    private final AchievementRepository achievementRepository;
    private final UserAchievementRepository userAchievementRepository;
    private final UserRepository userRepository;
    private final UserAssetRepository userAssetRepository;
    private final UserAccountStatRepository userAccountStatRepository;
    private final TitleService titleService;

    /**
     * 유저의 모든 업적 상태 조회
     */
    public List<AchievementDto.Response> getUserAchievements(Long userId) {
        // 1. 모든 업적 기준 데이터 조회
        List<Achievement> allAchievements = achievementRepository.findAll();

        // 2. 유저의 진행 내역 조회 및 Map 변환
        Map<AchievementCode, UserAchievement> progressMap = userAchievementRepository.findAllByUserIdWithAchievement(userId)
                .stream()
                .collect(Collectors.toMap(ua -> ua.getAchievement().getCode(), ua -> ua));

        // 3. 모든 업적을 보여주되, 진행 내역이 있으면 합쳐서 반환
        return allAchievements.stream()
                .map(a -> AchievementDto.Response.from(a, progressMap.get(a.getCode())))
                .toList();
        }

    /**
     * 업적 진행도 업데이트
     * @param increment 증가시킬 수치 (단순 세팅이 아니라 누적일 경우 사용)
     */
    @Transactional
    public void updateProgress(Long userId, AchievementCode code, int increment) {
        UserAchievement ua = userAchievementRepository.findByUserIdAndAchievementCode(userId, code)
                .orElseGet(() -> createInitialUserAchievement(userId, code));
            
        if (ua.isCompleted()) return;

        ua.updateProgress(ua.getCurrentProgress() + increment);
    }

    /**
     * 보상 수령 로직
     */
    @Transactional
    public AchievementDto.RewardResponse claimReward(Long userId, AchievementCode code) {
        UserAchievement ua = userAchievementRepository.findByUserIdAndAchievementCode(userId, code)
                .orElseThrow(() -> new IllegalArgumentException("해당 업적 진행 내역이 없습니다."));

        if (!ua.isCompleted()) throw new IllegalArgumentException("아직 달성되지 않은 업적입니다.");
        if (ua.isRewarded()) throw new IllegalArgumentException("이미 보상을 수령했습니다,");

        // 보상 수령 처리
        ua.markAsRewarded();

        // 유저 엔티티에 보상 반영
        User user = ua.getUser();
        Reward reward = ua.getAchievement().getReward();
        applyRewardToUser(user, reward);

        return new AchievementDto.RewardResponse(reward.getType(), reward.getValue(), reward.getLabel());
    }

    private void applyRewardToUser(User user, Reward reward) {
        switch (reward.getType()) {
            case GOLD -> {
                UserAsset asset = userAssetRepository.findByUser(user)
                        .orElseThrow(() -> new EntityNotFoundException("자산 정보를 찾을 수 없습니다."));
                asset.addGold(Integer.parseInt(reward.getValue()));
            }
            case POINT -> {
                UserAsset asset = userAssetRepository.findByUser(user)
                        .orElseThrow(() -> new EntityNotFoundException("자산 정보를 찾을 수 없습니다."));
                asset.addPoint(Integer.parseInt(reward.getValue()));
            }
            case EXP -> {
                UserAccountStat accountStat = userAccountStatRepository.findByUser(user)
                        .orElseThrow(() -> new EntityNotFoundException("계정 스탯을 찾을 수 없습니다."));
                accountStat.addExp(Integer.parseInt(reward.getValue()));
            }
            case TITLE -> {
                // 유저 엔티티에 칭호 추가 로직 (List<String> titles 등)
                titleService.grantTitle(user, reward.getValue());
            }
        }
    }

    /**
     * 유저의 특정 업적 진행 내역이 없을 경우 초기 레코드를 생성합니다.
     */
    private UserAchievement createInitialUserAchievement(Long userId, AchievementCode code) {
        // 1. 유저 존재 확인
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("유저를 찾을 수 없습니다. ID: " + userId));
        
        // 2. 마스터 업적 정보 존재 확인
        Achievement achievement = achievementRepository.findByCode(code)
                .orElseThrow(() -> new EntityNotFoundException("존재하지 않는 업적 코드입니다: " + code));
        
        // 3. 신규 진행 내역 생성 및 저장
        UserAchievement newUserAchievement = UserAchievement.builder()
                .user(user)
                .achievement(achievement)
                .build();
                
        return userAchievementRepository.save(newUserAchievement);
}
}
