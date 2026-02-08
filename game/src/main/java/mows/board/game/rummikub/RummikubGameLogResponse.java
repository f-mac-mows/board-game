package mows.board.game.rummikub;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import mows.board.game.dto.GameLogResponse;

import java.util.List;

@Getter
@SuperBuilder
@NoArgsConstructor
public class RummikubGameLogResponse extends GameLogResponse {
    private Integer tileId;
    private List<Integer> tileIds;
    private String boardSnapshot; // 복기 핵심 필드
    private String memo;

    public static RummikubGameLogResponse from(RummikubGameLog entity) {
        return RummikubGameLogResponse.builder()
                .id(entity.getId())
                .gameId(entity.getGameId())
                .gameType(entity.getGameType())
                .nickname(entity.getNickname())
                .action(entity.getAction())
                .timestamp(entity.getTimestamp())
                .tileId(entity.getTileId())
                .tileIds(entity.getTileIds())
                .boardSnapshot(entity.getBoardSnapshot()) // 스냅샷 전달
                .memo(entity.getMemo())
                .build();
    }
}