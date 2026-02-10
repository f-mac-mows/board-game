package mows.board.game.rummikub;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter 
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RummikubStatusResponse {
    private List<RummikubBoardTileRequest> boardTiles; // 바닥 상태
    private List<RummikubTile> myHand;
    private String nextTurn;                           // 다음 턴 닉네임
    private int tilePoolCount;                         // 남은 타일 수
    private List<RummikubPlayerInfoDto> players;
}
