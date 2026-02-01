package mows.board.game.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mows.board.game.entity.User;
import mows.board.game.entity.UserAsset;
import mows.board.game.entity.UserStat;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserProfileResponse {
    String email;
    String nickname;

    @Builder.Default
    boolean isProfileCompleted = false;
    LocalDateTime createdAt;

    AssetDto asset;

    List<StatDto> stats;

    Long activeRoomId;

    public static UserProfileResponse of(User user, UserAsset asset, List<UserStat> stats, Long activeRoomId) {
        return UserProfileResponse.builder()
                .email(user.getEmail())
                .nickname(user.getNickname())
                .isProfileCompleted(user.isProfileCompleted())
                .createdAt(user.getCreatedAt())
                .asset(AssetDto.from(asset))
                .stats(stats.stream()
                        .map(StatDto::from)
                        .collect(Collectors.toList()))
                .activeRoomId(activeRoomId)
                .build();
    }
}
