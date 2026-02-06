package mows.board.game.util;

import org.springframework.stereotype.Component;

import mows.board.game.dto.GameEvent;

@Component
public class GameEventFactory {
    
    public GameEvent createDisconnectEvent(String gameType, String nickname) {
        String message = nickname + "님의 연결이 끊겼습니다.";
        
        // 범용적으로 사용할 타입을 정의하거나, 각 게임의 Enum 문자열을 사용
        return GameEvent.builder()
                .type("USER_DISCONNECTED") 
                .sender("SYSTEM")
                .gameType(gameType)
                .data(message)
                .build();
    }
}
