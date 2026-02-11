package mows.board.game.rummikub;

import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Controller;

import lombok.RequiredArgsConstructor;
import mows.board.game.exception.GameException;
import mows.board.game.repository.UserRepository;
import mows.board.game.type.GameErrorCode;

@Controller
@RequiredArgsConstructor
public class RummikubMessageController {
    private final RummikubService rummikubService;
    private final UserRepository userRepository;

    @MessageMapping("/game/rummikub/{roomId}/move")
    public void move(@DestinationVariable Long roomId, @Payload RummikubMoveRequest request, StompHeaderAccessor accessor) {
        rummikubService.recordTileMove(roomId, getNickname(accessor), request);
    }

    @MessageMapping("/game/rummikub/{roomId}/move-batch")
    public void moveBatch(@DestinationVariable Long roomId, @Payload RummikubBatchMoveRequest request, StompHeaderAccessor accessor) {
        rummikubService.recordBatchMove(roomId, getNickname(accessor), request);
    }

    private String getNickname(StompHeaderAccessor accessor) {
        String nickname = (String) accessor.getSessionAttributes().get("nickname");
        if (nickname == null) {
            String email = accessor.getUser().getName();
            nickname = userRepository.findByEmail(email)
                    .orElseThrow(() -> new GameException(GameErrorCode.USER_NOT_FOUND))
                    .getNickname();
            accessor.getSessionAttributes().put("nickname", nickname);
        }
        return nickname;
    }
}