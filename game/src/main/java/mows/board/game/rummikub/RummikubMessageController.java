package mows.board.game.rummikub;

import java.util.Map;
import java.util.Optional;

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
        // 1. 세션 속성을 가져오되, null이면 빈 맵을 기본값으로 사용하거나 에러 처리
        Map<String, Object> sessionAttributes = Optional.ofNullable(accessor.getSessionAttributes())
                .orElseThrow(() -> new GameException(GameErrorCode.SESSION_NOT_FOUND));

        // 2. 닉네임 확인 및 없을 경우 DB 조회 후 세션 저장
        String nickname = (String) sessionAttributes.get("nickname");

        if (nickname == null) {
            // 3. User 객체 및 Email null 체크 추가
            String email = Optional.ofNullable(accessor.getUser())
                    .map(java.security.Principal::getName)
                    .orElseThrow(() -> new GameException(GameErrorCode.UNAUTHORIZED));

            nickname = userRepository.findByEmail(email)
                    .orElseThrow(() -> new GameException(GameErrorCode.USER_NOT_FOUND))
                    .getNickname();

            // 4. 세션에 다시 저장 (위에서 sessionAttributes가 null이 아님을 보장함)
            sessionAttributes.put("nickname", nickname);
        }
        
        return nickname;
    }
}