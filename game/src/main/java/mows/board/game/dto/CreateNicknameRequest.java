package mows.board.game.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;

@Getter
public class CreateNicknameRequest {
    
    @NotBlank(message = "닉네임은 필수 입력값입니다.")
    @Size(min = 2, max = 16, message = "닉네임은 2자 이상 16자 이하로 입력해주세요.") // UI 깨짐 방지
    String nickname;
}
