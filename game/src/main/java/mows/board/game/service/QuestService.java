package mows.board.game.service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import mows.board.game.dto.QuestDto;
import mows.board.game.entity.Quest;
import mows.board.game.entity.Reward;
import mows.board.game.entity.User;
import mows.board.game.entity.UserQuest;
import mows.board.game.listener.RewardProvider;
import mows.board.game.repository.QuestRepository;
import mows.board.game.repository.UserQuestRepository;
import mows.board.game.repository.UserRepository;
import mows.board.game.type.GameType;
import mows.board.game.type.TaskType;

@Service
@RequiredArgsConstructor
public class QuestService {

    private final QuestRepository questRepository;
    private final UserQuestRepository userQuestRepository;
    private final UserRepository userRepository;
    private final RewardProvider rewardProvider;

    private final ZoneId KST_ZONE = ZoneId.of("Asia/Seoul");

    /**
     * 오늘의 데일리 퀘스트 목록 가져오기 (없으면 새로 할당)
     */
    @Transactional
    public List<QuestDto.Response> getDailyQuests(@NonNull Long userId) {
        // ✅ 서버 OS 시간과 무관하게 한국 날짜 기준
        LocalDate today = LocalDate.now(KST_ZONE); 
        List<UserQuest> userQuests = userQuestRepository.findAllByUserIdAndAssignedDate(userId, today);
        
        // 오늘 할당된 퀘스트가 없다면 5개 랜덤 할당
        if (userQuests.isEmpty()) {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new EntityNotFoundException("유저가 없습니다."));
            
            List<Quest> masterQuests = questRepository.findRandomQuests(5);
            
            userQuests = masterQuests.stream()
                .map(mq -> UserQuest.builder()
                        .user(user)
                        .quest(mq)
                        .assignedDate(today)
                        .currentValue(0)
                        .isCompleted(false)
                        .isClaimed(false)
                        .build())
                .map(userQuestRepository::save)
                .toList();
        }

        return userQuests.stream().map(this::toResponseDto).toList();
    }

    /**
     * 퀘스트 진행도 업데이트 (게임 종료 후 호출)
     */
    @Transactional
    public void updateProgress(Long userId, TaskType taskType, GameType gameType, int amount) {
        List<UserQuest> todayQuests = userQuestRepository.findAllByUserIdAndAssignedDate(userId, LocalDate.now(KST_ZONE));

        System.out.println("🔍 찾은 퀘스트 개수: " + todayQuests.size());

        for (UserQuest uq : todayQuests) {
            Quest master = uq.getQuest();
            
            // TaskType과 GameType이 일치하는지 확인 (gameType은 null일 수 있음)
            boolean isSameTask = master.getTaskType() == taskType;
            boolean isSameGame = master.getGameType() == null || master.getGameType() == gameType;

            if (isSameTask && isSameGame && !uq.isCompleted()) {
                System.out.println("🎯 매칭된 퀘스트 발견: " + master.getTitle());
                uq.incrementProgress(amount);
            }
        }
    }

    /**
     * 보상 수령 처리
     */
    @Transactional
    public QuestDto.RewardInfo claimReward(Long userId, Long questId) {
        UserQuest uq = userQuestRepository.findByUserIdAndQuestIdAndAssignedDate(userId, questId, LocalDate.now())
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 퀘스트입니다."));

        if (!uq.isCompleted()) throw new IllegalStateException("아직 완료되지 않은 퀘스트입니다.");
        if (uq.isClaimed()) throw new IllegalStateException("이미 보상을 수령했습니다.");

        uq.markAsClaimed();

        User user = uq.getUser();
        Reward reward = uq.getQuest().getReward();
        rewardProvider.apply(user, reward);

        return new QuestDto.RewardInfo(
            uq.getQuest().getReward().getType(),
            uq.getQuest().getReward().getValue(),
            uq.getQuest().getReward().getLabel()
        );
    }

    private QuestDto.Response toResponseDto(UserQuest uq) {
        Quest q = uq.getQuest();
        return QuestDto.Response.builder()
                .id(q.getId().toString())
                .title(q.getTitle())
                .description(q.getDescription())
                .targetValue(q.getTargetValue())
                .currentValue(uq.getCurrentValue())
                .isCompleted(uq.isCompleted())
                .isClaimed(uq.isClaimed())
                .taskType(q.getTaskType().name())
                .gameType(q.getGameType() != null ? q.getGameType().name() : null)
                .reward(new QuestDto.RewardInfo(q.getReward().getType(), q.getReward().getValue(), q.getReward().getLabel()))
                .build();
    }
}
