package mows.board.game.entity;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserAccountStat {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    private Integer level;
    private Long exp;
    private Long requiredExp;
    private Integer totalGamesPlayed;

    @Builder
    public UserAccountStat(User user) {
        this.user = user;
        this.level = 1;
        this.exp = 0L;
        this.requiredExp = 100L;
        this.totalGamesPlayed = 0;
    }

    /**
     * 단순 경험치 추가 (보상 시스템 등에서 호출)
     */
    public List<Reward> addExp(Long amount, List<LevelMaster> levelTable) {
        this.exp += amount;
        return checkLevelUp(levelTable);
    }

    public List<Reward> updateMatchResult(String result, GameMaster master, List<LevelMaster> levelTable) {
        switch (result) {
            case "WIN" -> this.exp += master.getWinExp();
            case "LOSS" -> this.exp += master.getLossExp();
            case "DRAW" -> this.exp += master.getDrawExp();
        }
        this.totalGamesPlayed++;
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

            // 현재 레벨 정보를 바탕으로 requiredExp 갱신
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
