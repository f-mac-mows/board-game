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
    
    private Integer tileId;      // 이동한 타일 ID
    private Integer fromX;       // 이전 좌표 (null이면 손패에서 나온 것)
    private Integer fromY;
    private Integer toX;         // 대상 좌표
    private Integer toY;
    
    // 세트 단위 이동일 경우를 위해 (선택 사항)
    private List<Integer> tileIds; 

    public static RummikubGameLog ofMove(Long gameId, String nickname, Integer tileId, 
                                        Integer fromX, Integer fromY, Integer toX, Integer toY) {
        return RummikubGameLog.builder()
                .gameId(gameId)
                .nickname(nickname)
                .gameType(GameType.RUMMIKUB)
                .action(LogAction.TILE_MOVE)
                .tileId(tileId)
                .fromX(fromX)
                .fromY(fromY)
                .toX(toX)
                .toY(toY)
                .timestamp(LocalDateTime.now())
                .build();
    }
}