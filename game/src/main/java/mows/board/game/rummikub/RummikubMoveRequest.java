package mows.board.game.rummikub;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class RummikubMoveRequest {
    private Integer tileId;
    private String tileValue;
    private Double toX;
    private Double toY;
    private Long setId;
}