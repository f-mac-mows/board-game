package mows.board.game.rummikub.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter @Setter @Builder
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RummikubBoardTile {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_id")
    private RummikubGame game;

    @Column(name = "tile_id")
    private int tileId;

    @Column(name = "tile_value")
    private String tileValue; // "RED_10" 등
    
    private double x;
    private double y;

    @Column(name = "z_index")
    private int zIndex;

    @Column(name = "set_id")
    private Integer setId; // 클라이언트가 자석 효과로 붙여놓은 그룹 ID

    public void setGame(RummikubGame game) {
        this.game = game;
    }
}