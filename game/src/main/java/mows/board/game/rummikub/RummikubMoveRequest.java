package mows.board.game.rummikub;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class RummikubMoveRequest {
    private String nickname;
    private Integer tileId;
    
    // 시작 좌표 (손패에서 꺼낼 때는 null일 수 있음)
    private Integer fromX;
    private Integer fromY;
    
    // 목적지 좌표
    private Integer toX;
    private Integer toY;
}