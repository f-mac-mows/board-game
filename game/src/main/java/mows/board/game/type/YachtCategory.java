package mows.board.game.type;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum YachtCategory {
    ONES("Ones"), TWOS("Twos"), THREES("Threes"), 
    FOURS("Fours"), FIVES("Fives"), SIXES("Sixes"),
    CHOICE("Choice"), FOUR_OF_A_KIND("4 of a Kind"), 
    FULL_HOUSE("Full House"), SMALL_STRAIGHT("Small Straight"), 
    LARGE_STRAIGHT("Large Straight"), YACHT("Yacht");

    private final String label;
}
