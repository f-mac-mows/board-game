package mows.board.game.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mows.board.game.entity.User;
import mows.board.game.entity.UserAccountStat;
import mows.board.game.entity.UserAsset;
import mows.board.game.entity.UserStat;
import mows.board.game.entity.UserTitle;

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
    
    String activeTitle;
    String titleColor;

    AccountStatDto aStat;

    AssetDto asset;

    List<StatDto> stats;

    Long activeRoomId;

    public static UserProfileResponse of(User user, UserAccountStat aStat, UserAsset asset, List<UserStat> stats, Long activeRoomId, UserTitle activeTitle) {
        return UserProfileResponse.builder()
                .email(user.getEmail())
                .nickname(user.getNickname())
                .isProfileCompleted(user.isProfileCompleted())
                .createdAt(user.getCreatedAt())
                .activeTitle(activeTitle != null ? activeTitle.getTitle().getName() : null)
                .titleColor(activeTitle != null ? activeTitle.getTitle().getColorCode() : null)
                .aStat(AccountStatDto.from(aStat))
                .asset(AssetDto.from(asset))
                .stats(stats.stream()
                        .map(StatDto::from)
                        .collect(Collectors.toList()))
                .activeRoomId(activeRoomId)
                .build();
    }
}
