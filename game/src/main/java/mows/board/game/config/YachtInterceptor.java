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
import mows.board.game.entity.User;
import mows.board.game.repository.UserRepository;

@Component
@RequiredArgsConstructor
public class YachtInterceptor implements ChannelInterceptor{
    
    private final JwtTokenProvider jwtTokenProvider;
    private final UserRepository userRepository;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            String token = accessor.getFirstNativeHeader("Authorization");
            if (token != null && token.startsWith("Bearer ")) {
                token = token.substring(7);
                if (jwtTokenProvider.validateToken(token)) {
                    String email = jwtTokenProvider.getEmail(token);

                    User user = userRepository.findByEmail(email).orElse(null);
                    
                    if (user != null && user.getNickname() != null) {
                        // 세션에 이메일과 닉네임 모두 저장
                        accessor.getSessionAttributes().put("email", email);
                        accessor.getSessionAttributes().put("nickname", user.getNickname());
                        accessor.setUser(() -> user.getNickname()); // Principal을 닉네임으로!
                    } else {
                        // 닉네임이 없는 경우(최초 OAuth 로그인 후 설정 전) 처리
                        accessor.getSessionAttributes().put("email", email);
                        accessor.setUser(() -> email);
                    }
                } else {
                    throw new AccessDeniedException("유효하지 않은 토큰입니다.");
                }
            }
        }

        else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            String destination = accessor.getDestination();
            String gameId = extractGameId(destination);
            
            if (gameId != null) {
                accessor.getSessionAttributes().put("gameId", gameId);
            }

            if (accessor.getUser() != null) {
                accessor.getSessionAttributes().put("email", accessor.getUser().getName());
            }
            
            // CONNECT 시점에 넣어둔 nickname을 가져와서 재할당
            String nickname = (String) accessor.getSessionAttributes().get("nickname");
            if (nickname != null) {
                accessor.getSessionAttributes().put("nickname", nickname);
            }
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
