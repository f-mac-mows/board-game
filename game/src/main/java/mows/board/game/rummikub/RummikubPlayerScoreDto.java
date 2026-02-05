package mows.board.game.rummikub;

import lombok.Builder;
import lombok.Getter;
import java.util.List;

@Getter
@Builder
public class RummikubPlayerScoreDto {
    private String nickname;
    private int score;               // 남은 타일들의 숫자 합 (벌점)
    private List<RummikubTile> remainingTiles; // 게임 종료 시점에 들고 있던 타일들
    private boolean isWinner;        // 승리 여부
}