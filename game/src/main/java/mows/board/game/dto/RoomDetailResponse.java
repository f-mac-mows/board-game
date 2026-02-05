package mows.board.game.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mows.board.game.type.GameStatus;
import mows.board.game.type.GameType;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoomDetailResponse {
    private Long roomId;
    private String title;
    private GameStatus status;
    private GameType gameType;
    private Long currentGameId;
    private List<PlayerInfoResponse> players;
}
