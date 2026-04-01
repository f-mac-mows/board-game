package mows.board.game.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import mows.board.game.entity.GameHistory;
import mows.board.game.entity.GameMaster;
import mows.board.game.entity.Reward;
import mows.board.game.entity.User;
import mows.board.game.exception.GameException;
import mows.board.game.listener.RewardProvider;
import mows.board.game.repository.GameHistoryRepository;
import mows.board.game.repository.UserRepository;
import mows.board.game.type.GameErrorCode;
import mows.board.game.type.GameType;

@Service
@RequiredArgsConstructor
public class GameHistoryService {

    private final GameHistoryRepository gameHistoryRepository;
    private final UserRepository userRepository;
    private final MasterDataService masterDataService;
    private final RewardProvider rewardProvider;

    /**
     * 전적 저장 (게임 종료 시 호출)
     */
    public void recordGame(Long gameId, GameType gameType, List<Long> playerIds, Long winnerId, Map<String, Object> detail) {
        GameHistory history = GameHistory.builder()
                .gameId(gameId)
                .gameType(gameType)
                .playerIds(playerIds)
                .winnerId(winnerId)
                .gameDetail(detail)
                .build();
        gameHistoryRepository.save(Objects.requireNonNull(history));
    }

    /**
     * 특정 유저의 최근 전적 조회
     */
    public List<GameHistory> getRecentHistories(Long userId) {
        // playerIds 리스트에 userId가 포함된 것을 최신순으로 10개 조회
        return gameHistoryRepository.findTop10ByPlayerIdsContainingOrderByCreatedAtDesc(userId);
    }

    @Transactional
    public void processDoubleReward(@NonNull String id, @NonNull Long userId) {
        // 1. 전적 데이터 조회
        GameHistory history = gameHistoryRepository.findById(id)
                .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND));

        // 2. 권한 확인 (해당 게임의 참여자인지)
        if (!history.getPlayerIds().contains(userId)) {
            throw new GameException(GameErrorCode.INVALID_ARGUMENT, "해당 게임의 참여자가 아닙니다.");
        }

        // 3. 이미 보상을 받았는지 체크 및 상태 변경 (Domain Logic 호출)
        history.markAsRewarded();
        
        // 3. 추가 보상 계산 및 지급
        applyBonusRewards(userId, history);

        gameHistoryRepository.save(history);
    }

    private void applyBonusRewards(@NonNull Long userId, GameHistory history) {
        User user = userRepository.findById(userId).orElseThrow();
        GameMaster master = masterDataService.getGameSetting(Objects.requireNonNull(history.getGameType()));

        // 예: 승리자라면 승리 보상을 한 번 더, 아니라면 패배 보상을 한 번 더 주는 정책
        boolean isWinner = userId.equals(history.getWinnerId());
        Reward bonusReward = isWinner ? master.getWinReward() : master.getLossReward();

        // 4. RewardProvider를 통해 안전하게 지급
        if (bonusReward != null) {
            rewardProvider.apply(user, bonusReward);
        }
    }
}
