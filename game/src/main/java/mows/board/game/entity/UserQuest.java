package mows.board.game.entity;

import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "quest_id", "assigned_date"}))
public class UserQuest {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    private Quest quest;

    private Integer currentValue;
    private boolean isCompleted;
    private boolean isClaimed;

    private LocalDate assignedDate;

    public void incrementProgress(int amount) {
        if (this.isCompleted) return;
        if (this.currentValue == null) this.currentValue = 0;

        this.currentValue += amount;
        
        if (this.currentValue >= quest.getTargetValue()) {
            this.isCompleted = true;
        }
    }

    public void markAsClaimed() {
        if (!this.isCompleted) {
            throw new IllegalStateException("완료되지 않은 퀘스트는 보상을 받을 수 없습니다.");
        }
        this.isClaimed = true;
    }

}
