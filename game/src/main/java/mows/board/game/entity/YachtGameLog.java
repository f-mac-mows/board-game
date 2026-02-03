package mows.board.game.entity;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.annotation.TypeAlias;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import mows.board.game.type.GameType;
import mows.board.game.type.LogAction;
import mows.board.game.type.YachtCategory;

@Getter @SuperBuilder
@NoArgsConstructor @AllArgsConstructor
@TypeAlias("yacht")
public class YachtGameLog extends BaseGameLog {
    private YachtCategory category;
    private List<Integer> diceValues;

    public static YachtGameLog of(Long gameId, String nickname, LogAction action, List<Integer> diceValues) {
        return YachtGameLog.builder()
                .gameId(gameId)
                .nickname(nickname)
                .gameType(GameType.YACHT)
                .action(action)
                .diceValues(diceValues)
                .timestamp(LocalDateTime.now())
                .build();
    }
}
