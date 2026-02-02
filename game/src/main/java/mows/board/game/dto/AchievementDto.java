package mows.board.game.dto;

import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mows.board.game.entity.Achievement;
import mows.board.game.entity.UserAchievement;
import mows.board.game.type.AchievementCategory;
import mows.board.game.type.AchievementCode;
import mows.board.game.type.RewardType;

public class AchievementDto {

    @Getter
    @Builder
    public static class Response {
        private AchievementCode id; // 프론트엔드 인터페이스에 맞춰 code를 id로 전달
        private AchievementCategory category;
        private String title;
        private String description;
        private String icon;
        private int maxProgress;
        private RewardResponse reward;
        private boolean isHidden;
        
        // 유저 진행 정보 (Join 결과)
        private int currentProgress;
        private boolean isCompleted;
        private String completedAt;
        private boolean isRewarded;

        // --- Mapper ---
        public static Response from(Achievement a, UserAchievement ua) {
            return Response.builder()
                .id(a.getCode())
                .category(a.getCategory())
                .title(a.getTitle())
                .description(a.getDescription())
                .icon(a.getIcon())
                .maxProgress(a.getMaxProgress())
                .reward(new RewardResponse(a.getReward().getType(), a.getReward().getValue(), a.getReward().getLabel()))
                .isHidden(a.isHidden())
                // 진행 정보(ua)가 없으면 기본값 세팅
                .currentProgress(ua != null ? ua.getCurrentProgress() : 0)
                .isCompleted(ua != null ? ua.isCompleted() : false)
                .isRewarded(ua != null ? ua.isRewarded() : false)
                .completedAt(ua != null && ua.getCompletedAt() != null ? ua.getCompletedAt().toString() : null)
                .build();
        }
    }

    @Getter
    @AllArgsConstructor
    public static class RewardResponse {
        private RewardType type;
        private String value;
        private String label;
    }

    @Getter
    @NoArgsConstructor
    public static class ProgressUpdate {
        @Enumerated(EnumType.STRING)
        private AchievementCode achievementCode;
        private int increment;
    }
}