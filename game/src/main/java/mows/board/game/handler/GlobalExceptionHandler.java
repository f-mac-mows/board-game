package mows.board.game.handler;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import mows.board.game.dto.ErrorResponse;
import mows.board.game.exception.GameException;
import mows.board.game.type.GameErrorCode;

@RestControllerAdvice
public class GlobalExceptionHandler {

    // 게임 관련 예외 처리
    @ExceptionHandler(GameException.class)
    public ResponseEntity<ErrorResponse> handleGameException(GameException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.of(e.getErrorCode(), e.getMessage()));
    }
    
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getAllErrors().get(0).getDefaultMessage();
        // 유효성 검사 실패는 공통 에러 코드로 매핑
        return ResponseEntity.badRequest()
                .body(ErrorResponse.of(GameErrorCode.INVALID_ARGUMENT, message));
    }
    
    // 2. 표준 예외들을 GameErrorCode에 매핑하여 일관성 유지
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> handleIllegalState(IllegalStateException e) {
        return createErrorResponse(GameErrorCode.INVALID_STATE, e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgument(IllegalArgumentException e) {
        return createErrorResponse(GameErrorCode.INVALID_ARGUMENT, e.getMessage());
    }


    // 공통 응답 생성 헬퍼
    private ResponseEntity<ErrorResponse> createErrorResponse(GameErrorCode errorCode, String message) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.builder()
                        .code(errorCode.getCode())
                        .message(message != null ? message : errorCode.getDefaultMessage())
                        .build());
    }
}
