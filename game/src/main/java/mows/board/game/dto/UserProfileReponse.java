package mows.board.game.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mows.board.game.entity.UserAsset;
import mows.board.game.entity.UserStat;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserProfileReponse{
    String email;
    String nickname;
    LocalDateTime createdAt;

    UserAsset asset;

    UserStat stat;
}
