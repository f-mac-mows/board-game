package mows.board.game.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import mows.board.game.type.RewardType;

public class QuestDto {

    @Getter
    @Builder
    public static class Response {
        private String id;
        private String title;
        private String description;
        private Integer targetValue;
        private Integer currentValue;
        private boolean isCompleted;
        private boolean isClaimed;
        private RewardInfo reward;
        private String taskType;
        private String gameType;
    }

    @Getter
    @AllArgsConstructor
    public static class RewardInfo {
        private RewardType type;
        private String value;
        private String label;
    }
}