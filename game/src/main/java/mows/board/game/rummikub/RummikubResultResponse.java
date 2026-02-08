package mows.board.game.rummikub;

import java.util.List;

import lombok.Builder;
import lombok.Getter;

@Getter @Builder
public class RummikubResultResponse {
    private String winnerNickname;
    private Long gameId;             // 복기용 로그 조회를 위해 ID 포함 권장
    private List<RummikubPlayerScoreDto> finalScores; 
}