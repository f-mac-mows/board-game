package mows.board.game.dto;

import java.util.List;

import lombok.Builder;
import lombok.Getter;
import mows.board.game.entity.YachtScoreCard;

@Getter
@Builder
public class YachtResultResponse {
    private List<YachtScoreCard> scoreCards;
    private String winnerNickname;
    private boolean isDraw;
}
