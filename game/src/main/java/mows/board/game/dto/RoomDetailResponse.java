package mows.board.game.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mows.board.game.type.GameStatus;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoomDetailResponse {
    private Long roomId;
    private String title;
    private GameStatus status;
    private Long currentGameId;
    private List<PlayerInfoResponse> players;
}
