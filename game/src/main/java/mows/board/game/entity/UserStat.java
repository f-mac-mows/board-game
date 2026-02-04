package mows.board.game.entity;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mows.board.game.type.GameType;

@Entity
@Table(name = "user_stats")
@Getter @Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class UserStat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;
    
    @Enumerated(EnumType.STRING)
    private GameType gameType;

    @Builder.Default
    private Integer level = 1;
    
    @Builder.Default
    private Long exp = 0L;

    private Long requiredExp;

    @Builder.Default
    private Integer wins = 0;

    @Builder.Default
    private Integer losses = 0;

    @Builder.Default
    private Integer draws = 0;

    @Builder.Default
    private Integer mmr = 1000;

    public List<Reward> addExp(Long amount, List<LevelMaster> levelTable) {
        this.exp += amount;
        return checkLevelUp(levelTable);
    }

    public List<Reward> updateMatchResult(String result, GameMaster master, List<LevelMaster> levelTable) {
        switch (result) {
            case "WIN" -> {
                this.wins++;
                this.mmr += master.getWinMmr();
                this.exp += master.getWinExp();
            }
            case "LOSS" -> {
                this.losses++;
                this.mmr = Math.max(0, this.mmr - master.getLossMmr());
                this.exp += master.getLossExp();
            }
            case "DRAW" -> {
                this.draws++;
                this.exp += master.getDrawExp();
            }
        }
        return checkLevelUp(levelTable);
    }

    private List<Reward> checkLevelUp(List<LevelMaster> levelTable) {
        List<Reward> earnedRewards = new ArrayList<>();
        while (true) {
            final int currentLevel = this.level;
            LevelMaster levelInfo = levelTable.stream()
                .filter(m -> m.getLevel() == currentLevel)
                .findFirst()
                .orElse(null);

            // 현재 레벨의 요구 경험치를 필드에 동기화 (프론트 전달용)
            if (levelInfo != null) {
                this.requiredExp = levelInfo.getRequiredExp();
            }

            if (levelInfo != null && this.exp >= levelInfo.getRequiredExp()) {
                this.exp -= levelInfo.getRequiredExp();
                this.level++;
                if (levelInfo.getReward() != null) {
                    earnedRewards.add(levelInfo.getReward());
                }
            } else {
                break;
            }
        }
        return earnedRewards;
    }
}
