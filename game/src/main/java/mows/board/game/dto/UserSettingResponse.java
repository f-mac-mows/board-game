package mows.board.game.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mows.board.game.entity.UserSetting;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class UserSettingResponse {
    private Boolean isMuted;
    private Double volume;

    // 엔티티를 DTO로 변환하는 정적 팩토리 메서드
    public static UserSettingResponse from(UserSetting setting) {
        return new UserSettingResponse(
            setting.getIsMuted(),
            setting.getVolume()
        );
    }
}