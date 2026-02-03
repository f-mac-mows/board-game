package mows.board.game.dto;

import java.time.LocalDateTime;
import java.util.Map;

import lombok.Builder;
import lombok.Getter;
import mows.board.game.entity.GameHistory;
import mows.board.game.type.GameType;

@Getter
@Builder
public class GameHistoryResponse {
    private String id;
    private Long gameId;
    private GameType gameType;
    private String result;
    private Map<String, Object> detail;
    private LocalDateTime createdAt;
    private boolean isRewarded;

    public static GameHistoryResponse from(GameHistory history) {
        return GameHistoryResponse.builder()
                    .gameId(history.getGameId())
                    .gameType(history.getGameType())
                    .detail(history.getGameDetail())
                    .createdAt(history.getCreatedAt())
                    .isRewarded(history.isRewarded())
                    .build();
    }
}
