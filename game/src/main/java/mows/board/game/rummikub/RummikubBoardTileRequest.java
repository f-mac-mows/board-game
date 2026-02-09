package mows.board.game.rummikub;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mows.board.game.rummikub.entity.RummikubBoardTile;
import mows.board.game.rummikub.entity.RummikubGame;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RummikubBoardTileRequest {
    private int tileId;
    private String tileValue; // "RED_10"
    private double x;
    private double y;
    private int zIndex;
    private Integer setId; // 클라이언트에서 생성한 그룹 ID (자석 효과 뭉치)

    // Entity 변환 편의 메서드
    public RummikubBoardTile toEntity(RummikubGame game) {
        return RummikubBoardTile.builder()
                .game(game)
                .tileId(this.tileId)
                .tileValue(this.tileValue)
                .x(this.x)
                .y(this.y)
                .zIndex(this.zIndex)
                .setId(this.setId)
                .build();
    }
}
