package mows.board.game.rummikub;

import java.security.Principal;

import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

import lombok.RequiredArgsConstructor;
import mows.board.game.exception.GameException;
import mows.board.game.type.GameErrorCode;

@Controller
@RequiredArgsConstructor
public class RummikubMessageController {
    private final RummikubService rummikubService;

    @MessageMapping("/game/rummikub/{roomId}/move")
    public void move(@DestinationVariable Long roomId, @Payload RummikubMoveRequest request, Principal principal) {
        if (principal == null) {
            throw new GameException(GameErrorCode.USER_NOT_FOUND, "인증 정보를 찾을 수 없습니다.");
        }

        String nickname = principal.getName(); 
        rummikubService.recordTileMove(roomId, nickname, request);
    }

    @MessageMapping("/game/rummikub/{roomId}/move-batch")
    public void moveBatch(@DestinationVariable Long roomId, @Payload RummikubBatchMoveRequest request, Principal principal) {
        if (principal == null) {
            throw new GameException(GameErrorCode.USER_NOT_FOUND, "인증 정보를 찾을 수 없습니다.");
        }
        
        String nickname = principal.getName(); 
        rummikubService.recordBatchMove(roomId, nickname, request);
    }
}