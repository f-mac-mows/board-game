package mows.board.game.config;

import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.util.Map;

import org.springframework.lang.NonNull;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;

import lombok.RequiredArgsConstructor;
import mows.board.game.entity.User;
import mows.board.game.repository.UserRepository;

@Component
@RequiredArgsConstructor
public class GameInterceptor implements ChannelInterceptor{
    
    private final JwtTokenProvider jwtTokenProvider;
    private final UserRepository userRepository;

    @Override
    public Message<?> preSend(@NonNull Message<?> message,@NonNull MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) return message;

        Map<String, Object> sessionAttributes = accessor.getSessionAttributes();
        if (sessionAttributes == null) {
            return message;
        }

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            String token = accessor.getFirstNativeHeader("Authorization");

            if (token != null && token.startsWith("Bearer ")) {
                token = token.substring(7);

                if (jwtTokenProvider.validateToken(token)) {
                    String email = jwtTokenProvider.getEmail(token);
                    User user = userRepository.findByEmail(email).orElse(null);
                    
                    if (user != null) {
                        // Principal은 가장 확실한 식별자인 email로 설정
                        accessor.setUser(new StompPrincipal(user.getNickname()));
                        sessionAttributes.put("email", email);
                        sessionAttributes.put("nickname", user.getNickname());
                    }
                } else {
                    throw new AccessDeniedException("유효하지 않은 토큰입니다.");
                }
            }
        }

        else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            String[] gameInfo = extractGameInfo(accessor.getDestination());
            
            if (gameInfo != null ) {
                sessionAttributes.put("gameType", gameInfo[0]);
                sessionAttributes.put("gameId", gameInfo[1]);
            }

            if (accessor.getUser() != null) {
                sessionAttributes.put("email", accessor.getUser());
            }
            
            // CONNECT 시점에 넣어둔 nickname을 가져와서 재할당
            String nickname = (String) sessionAttributes.get("nickname");
            if (nickname != null) {
                sessionAttributes.put("nickname", nickname);
            }
        }
        

        return message;
    }

    private String[] extractGameInfo(String destination) {
        if (destination == null || !destination.startsWith("/topic/game/")) {
            return null;
        }
        
        // 예: /topic/game/RUMMIKUB/5 -> ["", "topic", "game", "RUMMIKUB", "5"]
        String[] parts = destination.split("/");
        if (parts.length >= 5) {
            return new String[]{parts[3], parts[4]}; // {gameType, gameId}
        }
        return null;
    }

}

record StompPrincipal(String name) implements java.security.Principal {
    @Override public String getName() { return name; }
}