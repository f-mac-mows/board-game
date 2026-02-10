package mows.board.game.rummikub;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode
@Builder
public class RummikubTile {
    private int id;
    private int number; // 1~13 (조커는 0)
    private TileColor color;

    public boolean isJoker() {
        return color == TileColor.JOKER;
    }

}