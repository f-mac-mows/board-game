package mows.board.game.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mows.board.game.type.GameType;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateRoomRequest {

    @NotBlank(message = "방 제목을 입력해주세요.")
    @Size(min = 2, max = 8, message = "방제목은 2자 ~ 8자 이내로 입력해주세요.")
    String title;
    
    @NotNull
    GameType gameType;
}
