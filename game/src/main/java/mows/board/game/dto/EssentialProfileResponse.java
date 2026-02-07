package mows.board.game.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import mows.board.game.entity.User;
import mows.board.game.entity.UserAccountStat;
import mows.board.game.entity.UserTitle;

@Getter @Builder @AllArgsConstructor
public class EssentialProfileResponse {
    String email;
    String nickname;
    boolean isProfileCompleted;
    LocalDateTime createdAt;
    String activeTitle;
    String titleColor;
    AccountStatDto aStat; // 계정 레벨 등
    Long activeRoomId;

    public static EssentialProfileResponse of(User user, UserAccountStat aStat, Long activeRoomId, UserTitle activeTitle) {
        return EssentialProfileResponse.builder()
                .email(user.getEmail())
                .nickname(user.getNickname())
                .isProfileCompleted(user.isProfileCompleted())
                .createdAt(user.getCreatedAt())
                .activeTitle(activeTitle != null ? activeTitle.getTitle().getName() : null)
                .titleColor(activeTitle != null ? activeTitle.getTitle().getColorCode() : null)
                .aStat(AccountStatDto.from(aStat))
                .activeRoomId(activeRoomId)
                .build();
    }
}