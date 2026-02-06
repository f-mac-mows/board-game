package mows.board.game.listener;

import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mows.board.game.dto.GameEvent;
import mows.board.game.util.GameEventFactory;

@Component
@RequiredArgsConstructor
@Slf4j
public class WebsocketEventListener {

    private final SimpMessagingTemplate messagingTemplate;
    private final GameEventFactory eventFactory;

    @EventListener
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());

        // 세션에서 닉네임과 게임ID 추출
        String nickname = (String) headerAccessor.getSessionAttributes().get("nickname");
        String gameType = (String) headerAccessor.getSessionAttributes().get("gameType");
        String gameId = (String) headerAccessor.getSessionAttributes().get("gameId");

        if (nickname != null && gameType != null && gameId != null) {
            GameEvent disconnectEvent = eventFactory.createDisconnectEvent(gameType, nickname);
            // 경로 예시: /topic/game/YACHT/1
            String destination = String.format("/topic/game/%s/%s", gameType, gameId);

            messagingTemplate.convertAndSend(destination, disconnectEvent);
            log.info("📡 Disconnect notification sent to {}: {}", destination, nickname);
        }
    }
}
