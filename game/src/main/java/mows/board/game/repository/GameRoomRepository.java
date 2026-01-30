package mows.board.game.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import mows.board.game.entity.GameRoom;
import mows.board.game.type.GameStatus;

public interface GameRoomRepository extends JpaRepository<GameRoom, Long> {
    List<GameRoom> findAllByStatusNotOrderByStatusDescCreatedAtDesc(GameStatus status);
    
    @Query("SELECT r From GameRoom r WHERE r.status != 'DELETED'")
    List<GameRoom> findAllActiveRooms();
}
