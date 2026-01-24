package mows.board.game.listener;

import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mows.board.game.dto.YachtEvent;

@Component
@RequiredArgsConstructor
@Slf4j
public class WebsocketEventListener {

    private final SimpMessagingTemplate messagingTemplate;

    @EventListener
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());

        // 세션에서 닉네임과 게임ID 추출
        String nickname = (String) headerAccessor.getSessionAttributes().get("nickname");
        String gameIdStr = (String) headerAccessor.getSessionAttributes().get("gameId");

        if (nickname != null && gameIdStr != null) {
            Long gameId = Long.parseLong(gameIdStr);

            // 상대에게 퇴장 알림 전송
            YachtEvent disconnectEvent = YachtEvent.builder()
                    .type(YachtEvent.EventType.USER_DISCONNECTED)
                    .sender("SYSTEM")
                    .data(nickname + "님의 연결이 끊겼습니다.")
                    .build();

            messagingTemplate.convertAndSend("/topic/game" + gameId, disconnectEvent);
        }
    }
}
