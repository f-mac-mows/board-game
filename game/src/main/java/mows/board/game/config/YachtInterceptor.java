package mows.board.game.config;

import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;


import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class YachtInterceptor implements ChannelInterceptor{
    
    private final JwtTokenProvider jwtTokenProvider;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            String token = accessor.getFirstNativeHeader("Authorization");
            if (token != null && token.startsWith("Bearer ")) {
                token = token.substring(7);
                if (jwtTokenProvider.validateToken(token)) {
                    String nickname = jwtTokenProvider.getNickname(token);
                    accessor.setUser(() -> nickname);
                    accessor.getSessionAttributes().put("nickname", nickname);
                    
                } else {
                    throw new AccessDeniedException("유효하지 않은 토큰입니다.");
                }
            }
        }

        else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            String gameId = extractGameId(accessor.getDestination());
            accessor.getSessionAttributes().put("gameId", gameId);
            accessor.getSessionAttributes().put("nickname", accessor.getUser().getName());
        }

        return message;
    }

    private String extractGameId(String destination) {
        if (destination == null || !destination.startsWith("/topic/game/")) {
        return null;
    }

    // "/topic/game/123" -> ["", "topic", "game", "123"] -> index 3 추출
    String[] parts = destination.split("/");
    return parts.length > 3 ? parts[3] : null;
    }
}
