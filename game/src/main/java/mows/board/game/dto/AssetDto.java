package mows.board.game.dto;

import lombok.Builder;
import lombok.Getter;

@Getter @Builder
public class AssetDto {
    private Long gold;
    private Long point;
}
