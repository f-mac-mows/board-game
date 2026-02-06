package mows.board.game.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class GameEvent {
    public enum EventType {
        USER_DISCONNECTED,
    }

    private String type;
    private String sender;
    private Object data;
    private String nextTurn;
    private Long remainingSeconds;
    private String gameType; // 어떤 게임인지 명시
}
