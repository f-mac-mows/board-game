package mows.board.game.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserProfileReponse{
    String email;
    String nickname;
    LocalDateTime createdAt;

    AssetDto asset;

    StatDto stat;
}
