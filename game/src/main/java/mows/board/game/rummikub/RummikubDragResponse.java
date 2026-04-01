package mows.board.game.rummikub;

import lombok.Builder;
import lombok.Getter;

/**
 * 실시간 드래그 정보 (공통 토픽 전송용)
 */
@Getter @Builder
public class RummikubDragResponse {
    private final String type = "TILE_DRAG";
    private String nickname;
    private Integer tileId;
    private String tileValue;
    private Long setId; // 👈 Long 타입 반영
    private Double x;
    private Double y;
}