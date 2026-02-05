package mows.board.game.rummikub;

import java.util.List;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class RummikubResultResponse {
    private String winnerNickname;
    private List<RummikubPlayerScoreDto> finalScores; // 최종 남은 타일 점수 합계 등
}