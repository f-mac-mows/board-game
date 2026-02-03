package mows.board.game.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mows.board.game.type.YachtCategory;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScoreRecordRequest {
    @NotBlank @Size(max = 20)
    private YachtCategory category;
}