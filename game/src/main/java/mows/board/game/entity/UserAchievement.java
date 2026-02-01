package mows.board.game.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "achievement_id"}))
public class UserAchievement {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "achievement_id")
    private Achievement achievement;

    private int currentProgress;
    private boolean isCompleted;
    private LocalDateTime completedAt;
    private boolean isRewarded;

    @Builder
    public UserAchievement(User user, Achievement achievement) {
        this.user = user;
        this.achievement = achievement;
        this.currentProgress = 0;
        this.isCompleted = false;
        this.isRewarded = false;
    }

    public void updateProgress(int progress) {
        if (this.isCompleted) return;
        this.currentProgress = Math.min(progress, achievement.getMaxProgress());
        if (this.currentProgress >= achievement.getMaxProgress()) {
            this.isCompleted = true;
            this.completedAt = LocalDateTime.now();
        }
    }

    public void markAsRewarded() {
        if (this.isCompleted) this.isRewarded = true;
    }
}