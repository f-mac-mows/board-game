package mows.board.game.rummikub.entity;

import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.BatchSize;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mows.board.game.entity.GameRoom;
import mows.board.game.type.GameStatus;

@Entity
@Getter @Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RummikubGame {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id")
    private GameRoom gameRoom;

    @Column(columnDefinition = "TEXT")
    private String tilePool;

    private String currentTurnNickname;

    @OneToMany(mappedBy = "game", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 10) // 추가: 한 번에 10개씩 묶어서 쿼리 실행
    @Builder.Default
    private List<RummikubPlayer> players = new ArrayList<>();

    @OneToMany(mappedBy = "game", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 100) // 추가
    @Builder.Default
    private List<RummikubBoardTile> boardTiles = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Builder.Default
    private GameStatus status = GameStatus.IN_PROGRESS;

    // 편의 메서드: 바닥 타일 갱신
    public void updateBoard(List<RummikubBoardTile> newTiles) {
        this.boardTiles.clear();
        newTiles.forEach(tile -> {
            tile.setGame(this);
            this.boardTiles.add(tile);
        });
    }
}