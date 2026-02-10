package mows.board.game.rummikub;

import java.util.List;

import lombok.Builder;
import lombok.Getter;

/**
 * 일괄 이동 정보 (공통 토픽 전송용)
 */
@Getter @Builder
public class RummikubBatchMoveResponse {
    private final String type = "TILE_BATCH_DRAG";
    private String nickname;
    private List<RummikubMoveRequest> updates;
}