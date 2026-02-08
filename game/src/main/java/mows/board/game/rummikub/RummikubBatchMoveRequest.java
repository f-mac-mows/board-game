package mows.board.game.rummikub;

import java.util.List;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class RummikubBatchMoveRequest {
    private List<RummikubMoveRequest> updates;
}