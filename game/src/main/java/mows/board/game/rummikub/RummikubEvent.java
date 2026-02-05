package mows.board.game.rummikub;

import lombok.*;

@Getter @Setter
@AllArgsConstructor
@Builder
public class RummikubEvent {
    public enum EventType { 
        TILE_DRAWN,      // 타일 한 장 뽑음
        TURN_SUBMITTED,  // 조합 제출 성공
        TURN_CHANGED,    // 턴이 넘어감 (타임아웃 포함)
        GAME_OVER,       // 게임 종료
        USER_DISCONNECTED // 유저 접속 끊김
    }

    private EventType type;
    private String sender;       // 액션을 취한 유저
    private Object data;         // RummikubGameResponse 또는 특정 메시지
    private String nextTurn;     // 다음 턴 유저 닉네임
    private Long remainingSeconds;
}