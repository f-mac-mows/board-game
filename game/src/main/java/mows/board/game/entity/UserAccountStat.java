package mows.board.game.entity;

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
    private Integer totalGamesPlayed;

    @Builder
    public UserAccountStat(User user) {
        this.user = user;
        this.level = 1;
        this.exp = 0L;
        this.totalGamesPlayed = 0;
    }

    // 경험치 추가 및 레벨업 로직
    public void addExp(int amount) {
        this.exp += amount;
        // 간단한 레벨업 알고리즘 (예: 다음 레벨 필요 경험치 = level * 1000)
        while (this.exp >= getRequiredExp()) {
            this.exp -= getRequiredExp();
            this.level++;
        }
    }

    public Long getRequiredExp() {
        return this.level * 1000L;
    }

    public void incrementGamesPlayed() {
        this.totalGamesPlayed++;
    }
}
