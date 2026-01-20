package mows.board.game.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class GameException extends RuntimeException {
    private final String errorCode;
    private final String message;
}
