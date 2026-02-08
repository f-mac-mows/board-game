package mows.board.game.rummikub;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class RummikubMoveRequest {
    private Integer tileId;
    private Double toX;
    private Double toY;
    private Integer setId;
}