package mows.board.game.rummikub;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RummikubPlayerInfoDto {
    private String nickname;
    private int handCount;
    private boolean isHasMelded;
}
