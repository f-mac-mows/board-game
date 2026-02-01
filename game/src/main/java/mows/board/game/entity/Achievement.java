package mows.board.game.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mows.board.game.type.AchievementCategory;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Achievement {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String code;

    @Enumerated(EnumType.STRING)
    private AchievementCategory category;

    private String title;
    private String description;
    private String icon;
    private int maxProgress;

    @Embedded
    private Reward reward;

    private boolean isHidden;

    @Builder
    public Achievement(String code, AchievementCategory category, String title, String description, 
                       String icon, int maxProgress, Reward reward, boolean isHidden) {
        this.code = code;
        this.category = category;
        this.title = title;
        this.description = description;
        this.icon = icon;
        this.maxProgress = maxProgress;
        this.reward = reward;
        this.isHidden = isHidden;
    }
}