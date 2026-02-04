package mows.board.game.entity;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mows.board.game.type.GameType;

@Entity
@Table(name = "game_master")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GameMaster {

    @Id @Enumerated(EnumType.STRING)
    private GameType gameType;

    private Long winExp;
    private Long lossExp;
    private Long drawExp;

    private Integer winMmr;
    private Integer lossMmr;

    @AttributeOverrides({
        @AttributeOverride(name = "type", column = @Column(name = "win_reward_type")),
        @AttributeOverride(name = "value", column = @Column(name = "win_reward_value")),
        @AttributeOverride(name = "label", column = @Column(name = "win_reward_label"))
    })
    private Reward winReward;

    @AttributeOverrides({
        @AttributeOverride(name = "type", column = @Column(name = "loss_reward_type")),
        @AttributeOverride(name = "value", column = @Column(name = "loss_reward_value")),
        @AttributeOverride(name = "label", column = @Column(name = "loss_reward_label"))
    })
    private Reward lossReward;

    @AttributeOverrides({
        @AttributeOverride(name = "type", column = @Column(name = "draw_reward_type")),
        @AttributeOverride(name = "value", column = @Column(name = "draw_reward_value")),
        @AttributeOverride(name = "label", column = @Column(name = "draw_reward_label"))
    })
    private Reward drawReward;
}
