package mows.board.game.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlayerInfoResponse {
    private String nickname;
    private Integer mmr;

    @Builder.Default
    private boolean isReady = false;
    private boolean isHost;
}
