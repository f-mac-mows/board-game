package mows.board.game.rummikub;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter @AllArgsConstructor
public class ParsedTile {
    private final String color;
    private final int number;
    private final boolean isJoker;

    public static ParsedTile from(String value) {
        if (value.startsWith("JOKER")) return new ParsedTile("ANY", 0, true);
        String[] parts = value.split("_");
        return new ParsedTile(parts[0], Integer.parseInt(parts[1]), false);
    }
}
