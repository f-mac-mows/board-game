package mows.board.game.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class EmailVerifyRequest {

    @NotBlank(message = "이메일은 필수 입력값입니다.")
    @Email(message = "올바른 이베일 형식이 아닙니다.")
    @Size(max = 50, message = "이메일은 최대 50자까지 입력 가능합니다.") // DoS 방지
    private String email;

    @NotBlank(message = "코드 입력은 필수 입력값입니다.")
    @Size(max = 6, message = "코드는 6자리를 넘길 수 없습니다.")
    private String code;
}