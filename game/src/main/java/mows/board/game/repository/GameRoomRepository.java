package mows.board.game.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import mows.board.game.entity.GameRoom;
import mows.board.game.type.GameStatus;

public interface GameRoomRepository extends JpaRepository<GameRoom, Long> {
    List<GameRoom> findAllByStatusNotOrderByStatusDescCreatedAtDesc(GameStatus status);
    List<GameRoom> findAllByOrderByCreatedAtDesc();
}
