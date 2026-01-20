package mows.board.game.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@Getter
@AllArgsConstructor
@Builder
public class DiceStatusResponse {
    private List<Integer> diceValues;
    private int remainingRolls;
    private String turnNickname;
}
