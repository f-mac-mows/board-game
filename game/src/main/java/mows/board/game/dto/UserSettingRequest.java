package mows.board.game.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class UserSettingRequest {
    private Boolean isMuted;
    private Double volume;
}