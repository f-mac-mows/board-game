package mows.board.game.dto;

import java.time.LocalDateTime;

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

    StatDto stat;

    Long activeRoomId;

    public static UserProfileResponse of(User user, UserAsset asset, UserStat stat, Long activeRoomId) {
        return UserProfileResponse.builder()
                .email(user.getEmail())
                .nickname(user.getNickname())
                .isProfileCompleted(user.isProfileCompleted())
                .createdAt(user.getCreatedAt())
                .asset(AssetDto.from(asset))
                .stat(StatDto.from(stat))
                .activeRoomId(activeRoomId)
                .build();
    }
}
