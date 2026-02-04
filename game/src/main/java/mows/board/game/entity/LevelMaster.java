package mows.board.game.entity;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mows.board.game.type.GameType;
import mows.board.game.type.LevelType;

@Entity
@Table(name = "level_master")
@Getter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class LevelMaster {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private LevelType levelType;
    @Enumerated(EnumType.STRING)
    private GameType gameType;
    
    private Integer level;
    private Long requiredExp;

    @Embedded
    private Reward reward;
}
