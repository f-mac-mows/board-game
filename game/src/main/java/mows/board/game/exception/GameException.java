package mows.board.game.exception;

import lombok.Getter;
import mows.board.game.type.GameErrorCode;

@Getter
public class GameException extends RuntimeException {
    private final GameErrorCode errorCode;

    public GameException(GameErrorCode errorCode) {
        super(errorCode.getDefaultMessage());
        this.errorCode = errorCode;
    }

    // 커스텀 메시지가 필요한 경우를 위한 생성자
    public GameException(GameErrorCode errorCode, String customMessage) {
        super(customMessage);
        this.errorCode = errorCode;
    }
}
