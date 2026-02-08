package mows.board.game.rummikub;

import java.util.Map;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class RummikubSyncResponse {
    private String type;
    private String nickname;
    private Map<String, Object> data;
}
