package mows.board.game.rummikub;

import java.util.List;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class RummikubSubmitRequest {
    private String nickname;
    private List<RummikubBoardTileRequest>  boardTiles; // 유저가 재구성한 바닥 전체 상황
    private List<RummikubTile> newHand;   // 제출 후 남은 유저의 손패
}