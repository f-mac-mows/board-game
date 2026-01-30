package mows.board.game.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
@AllArgsConstructor
@Builder
public class YachtEvent {
    public enum EventType { DICE_ROLLED, SCORE_RECORDED, TURN_CHANGED, GAME_OVER, USER_DISCONNECTED, KEEP_UPDATED }

    private EventType type;
    private String sender; // 액션을 취한 유저
    private Object data; // 주사위 값, 점수판 정보
    private String nextTurn; // 다음 턴 유저 닉네임
    private Long roomId;
    private Long remainingSeconds;
}
