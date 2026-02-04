package mows.board.game.dto;

import lombok.Builder;
import lombok.Getter;
import mows.board.game.entity.UserStat;
import mows.board.game.type.GameType;

@Getter @Builder
public class StatDto {
    private GameType gameType;
    private Integer level;
    private Long exp;
    private Long requiredExp;
    private Integer mmr;
    private Integer wins;
    private Integer draws;
    private Integer losses;

    public static StatDto from(UserStat stat) {
    if (stat == null) return null;
    return StatDto.builder()
            .gameType(stat.getGameType())
            .level(stat.getLevel())
            .mmr(stat.getMmr())
            .exp(stat.getExp())
            .requiredExp(stat.getRequiredExp())
            .wins(stat.getWins())
            .draws(stat.getDraws())
            .losses(stat.getLosses())
            .build();
}
}
