package mows.board.game.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import mows.board.game.type.GameErrorCode;

@Getter
@AllArgsConstructor
@Builder
public class ErrorResponse {
    private final String code; 
    private final String message;
    private final LocalDateTime timestamp;

    public static ErrorResponse of(GameErrorCode errorCode, String message) {
        return ErrorResponse.builder()
                .code(errorCode.getCode()) // "YACHT_2001" 등 커스텀 코드값
                .message(message)
                .timestamp(LocalDateTime.now())
                .build();
    }
}
