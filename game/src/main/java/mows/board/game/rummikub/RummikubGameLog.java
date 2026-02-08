package mows.board.game.rummikub;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.annotation.TypeAlias;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import mows.board.game.entity.BaseGameLog;
import mows.board.game.type.GameType;
import mows.board.game.type.LogAction;

@Getter @SuperBuilder
@NoArgsConstructor @AllArgsConstructor
@TypeAlias("rummikub")
public class RummikubGameLog extends BaseGameLog {
    
    private Integer tileId;      // 액션 대상 타일 ID (뽑기/개별 이동 등)
    private List<Integer> tileIds; // 턴 제출 시 포함된 타일 ID 리스트

    // 좌표 정보 (개별 이동 기록용)
    private Integer fromX;
    private Integer fromY;
    private Integer toX;
    private Integer toY;
    
    /**
     * [핵심] 복기용 바닥 스냅샷
     * 당시 바닥에 놓인 모든 타일의 ID, X, Y, setId 정보를 포함합니다.
     */
    private String boardSnapshot; 

    // 턴 제출용 정적 팩토리 메서드 추가
    public static RummikubGameLog ofSubmit(Long gameId, String nickname, List<Integer> tileIds, String snapshot, String memo) {
        return RummikubGameLog.builder()
                .gameId(gameId)
                .nickname(nickname)
                .gameType(GameType.RUMMIKUB)
                .action(LogAction.TURN_SUBMIT)
                .tileIds(tileIds)
                .boardSnapshot(snapshot)
                .memo(memo)
                .timestamp(LocalDateTime.now())
                .build();
    }
}