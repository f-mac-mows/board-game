package mows.board.game.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mows.board.game.entity.GameRoom;
import mows.board.game.type.GameStatus;
import mows.board.game.type.GameType;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GameRoomResponse {
    private Long id;
    private String title;
    private GameType gameType;
    private String hostNickname;

    private int currentPlayers;
    private int maxPlayers;
    private boolean isFull;

    private GameStatus status;
    private boolean canJoin;

    private String statusMessage;

    private LocalDateTime createdAt;

    public static GameRoomResponse from(GameRoom room) {
        boolean isFull = room.getCurrentPlayers() >= room.getMaxPlayers();

        boolean canJoin = (room.getStatus() == GameStatus.WAITING) && !isFull;

        return GameRoomResponse.builder()
                .id(room.getId())
                .title(room.getTitle())
                .gameType(room.getGameType())
                .hostNickname(room.getHostNickname())
                .currentPlayers(room.getCurrentPlayers())
                .maxPlayers(room.getMaxPlayers())
                .isFull(isFull)
                .status(room.getStatus())
                .canJoin(canJoin)
                .statusMessage(determineStatusMessage(room))
                .createdAt(room.getCreatedAt())
                .build();
    }

    private static String determineStatusMessage(GameRoom room) {
        return switch (room.getStatus()) {
            case WAITING -> room.getCurrentPlayers() >= room.getMaxPlayers() ? "정원 초과" : "입장 대기";
            case IN_PROGRESS -> "게임 중";
            case FINISHED -> "종료됨";
            case DELETED -> "삭제됨";
        };
    }
}
