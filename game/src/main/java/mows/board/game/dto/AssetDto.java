package mows.board.game.dto;

import lombok.Builder;
import lombok.Getter;
import mows.board.game.entity.UserAsset;

@Getter @Builder
public class AssetDto {
    private Long gold;
    private Long point;

    public static AssetDto from(UserAsset asset) {
    if (asset == null) return null;
    return AssetDto.builder()
            .gold(asset.getGold())
            .point(asset.getPoint())
            .build();
    }
}
