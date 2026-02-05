package mows.board.game.rummikub;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;

@Getter
@AllArgsConstructor
@EqualsAndHashCode
public class RummikubTile {
    private final int id;
    private final int number; // 1~13 (조커는 0)
    private final TileColor color;

    public boolean isJoker() {
        return color == TileColor.JOKER;
    }

}
