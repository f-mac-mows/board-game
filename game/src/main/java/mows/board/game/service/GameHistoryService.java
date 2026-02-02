package mows.board.game.service;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import mows.board.game.entity.GameHistory;
import mows.board.game.repository.GameHistoryRepository;
import mows.board.game.type.GameType;

@Service
@RequiredArgsConstructor
public class GameHistoryService {

    private final GameHistoryRepository gameHistoryRepository;

    /**
     * 전적 저장 (게임 종료 시 호출)
     */
    public void recordGame(GameType gameType, List<Long> playerIds, Long winnerId, Map<String, Object> detail) {
        GameHistory history = GameHistory.builder()
                .gameType(gameType)
                .playerIds(playerIds)
                .winnerId(winnerId)
                .gameDetail(detail)
                .build();
        gameHistoryRepository.save(history);
    }

    /**
     * 특정 유저의 최근 전적 조회
     */
    public List<GameHistory> getRecentHistories(Long userId) {
        // playerIds 리스트에 userId가 포함된 것을 최신순으로 10개 조회
        return gameHistoryRepository.findTop10ByPlayerIdsContainingOrderByCreatedAtDesc(userId);
    }
}
