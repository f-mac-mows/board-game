package mows.board.game.dto;

import lombok.Builder;
import lombok.Getter;
import mows.board.game.entity.UserAccountStat;

@Getter @Builder
public class AccountStatDto {
    private Integer level;
    private Long currentExp;
    private Long requiredExp;
    private Integer totalGamesPlayed;

    public static AccountStatDto from(UserAccountStat aStat) {
        if (aStat == null) return null;
        return AccountStatDto.builder()
                .level(aStat.getLevel())
                .currentExp(aStat.getExp())
                .requiredExp(aStat.getRequiredExp())
                .totalGamesPlayed(aStat.getTotalGamesPlayed())
                .build();
    }
}
