package mows.board.game.dto;

import java.util.List;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import mows.board.game.entity.YachtGameLog;
import mows.board.game.type.YachtCategory;

@Getter
@SuperBuilder
@NoArgsConstructor
public class YachtGameLogResponse extends GameLogResponse {
    private YachtCategory category;
    private List<Integer> diceValues;

    public static YachtGameLogResponse from(YachtGameLog entity) {
        return YachtGameLogResponse.builder()
                .id(entity.getId())
                .gameId(entity.getGameId())
                .gameType(entity.getGameType())
                .nickname(entity.getNickname())
                .action(entity.getAction())
                .timestamp(entity.getTimestamp())
                .category(entity.getCategory())
                .diceValues(entity.getDiceValues())
                .build();
    }
}