package mows.board.game.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.SQLRestriction;

import jakarta.persistence.*;
import lombok.*;
import mows.board.game.type.GameType;
import mows.board.game.type.GameStatus;

@Entity
@Table(name = "game_rooms")
@Getter @Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
@SQLRestriction("status <> 'DELETED'")
public class GameRoom {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private String title;
    private String hostNickname;

    @Enumerated(EnumType.STRING)
    private GameType gameType;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    private GameStatus status = GameStatus.WAITING;

    private int maxPlayers;
    
    @Builder.Default
    private int currentPlayers = 1;

    private Long currentGameId;

    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        this.createdAt = LocalDateTime.now();
    }

    public void join() {
        if (this.status != GameStatus.WAITING) {
            throw new IllegalStateException("현재 대기 중인 방이 아닙니다.");
        }
        if (this.currentPlayers >= this.maxPlayers) {
            throw new IllegalStateException("방이 가득 찼습니다.");
        }
        this.currentPlayers++;
    }

    public void leave() {
        if (this.currentPlayers > 0) {
            this.currentPlayers--;
        }
    }

    public void start() {
        if (this.status != GameStatus.WAITING) {
            throw new IllegalStateException("이미 시작되었거나 종료된 방입니다.");
        }
        if (this.currentPlayers < 2) {
            throw new IllegalStateException("최소 2명 이상의 인원이 필요합니다.");
        }
        this.status = GameStatus.IN_PROGRESS;
    }

    public void finish() {
        if (this.status != GameStatus.IN_PROGRESS) {
            throw new IllegalStateException("진행 중인 게임만 종료할 수 있습니다.");
        }
        this.status = GameStatus.FINISHED;
    }

    public void backToWaiting() {
        this.status = GameStatus.WAITING;
        this.currentGameId = null;
    }
    
    public void delete() {
        this.status = GameStatus.DELETED;
    }
}