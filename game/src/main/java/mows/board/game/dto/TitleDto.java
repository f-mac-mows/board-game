package mows.board.game.dto;

import lombok.Builder;
import lombok.Getter;
import mows.board.game.entity.Title;
import mows.board.game.entity.UserTitle;
import mows.board.game.type.TitleCode;

public class TitleDto {

    @Getter
    @Builder
    public static class Response {
        private TitleCode code;
        private String name;
        private String description;
        private String colorCode;
        private boolean isEquipped;
        private String acquiredAt;

        public static Response from(UserTitle ut) {
            Title t = ut.getTitle();
            return Response.builder()
                .code(t.getCode())
                .name(t.getName())
                .description(t.getDescription())
                .colorCode(t.getColorCode())
                .isEquipped(ut.isEquipped())
                .acquiredAt(ut.getAcquiredAt().toString())
                .build();
        }
    }
}
