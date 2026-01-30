package mows.board.game.dto;

import java.util.List;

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
    private YachtEvent.EventType type;
    private String sender;
    private List<Integer> keepIndices;
    private Long remainingSeconds;
}
