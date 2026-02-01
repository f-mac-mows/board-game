package mows.board.game.dto;

import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KeepIndicesRequest {
    @NotNull
    private YachtEvent.EventType type;
    @NotBlank @Size(max = 16)
    private String sender;
    @Size(max = 5)
    private List<Integer> keepIndices;
    @PositiveOrZero @Max(45)
    private Long remainingSeconds;
}
