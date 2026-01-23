package mows.board.game.dto;

import lombok.Builder;
import lombok.Getter;

@Getter @Builder
public class StatDto {
    private Integer level;
    private Integer mmr;
    private Integer wins;
    private Integer draws;
    private Integer lossess;
}
