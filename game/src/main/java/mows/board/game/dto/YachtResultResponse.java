package mows.board.game.dto;

import java.util.List;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class YachtResultResponse {
    private List<ScoreCardResponse> scoreCards;
    private String winnerNickname;
    private boolean isDraw;
}
