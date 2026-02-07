package mows.board.game.dto;

import java.util.List;
import java.util.stream.Collectors;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import mows.board.game.entity.UserAsset;
import mows.board.game.entity.UserStat;

@Getter @Builder @AllArgsConstructor
public class UserGameDataResponse {
    AssetDto asset;      // 골드, 포인트
    List<StatDto> stats; // 게임별 스탯

    public static UserGameDataResponse of(UserAsset asset, List<UserStat> stats) {
        return UserGameDataResponse.builder()
                .asset(AssetDto.from(asset))
                .stats(stats.stream()
                        .map(StatDto::from)
                        .collect(Collectors.toList()))
                .build();
    }
}