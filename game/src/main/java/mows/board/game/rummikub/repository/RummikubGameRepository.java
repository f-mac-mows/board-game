package mows.board.game.rummikub.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import mows.board.game.rummikub.entity.RummikubGame;

public interface RummikubGameRepository extends JpaRepository<RummikubGame, Long> {

    @Query("SELECT g FROM RummikubGame g " +
           "JOIN FETCH g.gameRoom " +      // 🔥 추가: GameRoom을 한꺼번에 가져옴
           "LEFT JOIN FETCH g.players " + 
           "WHERE g.gameRoom.id = :roomId")
    Optional<RummikubGame> findGameDetail(@Param("roomId") Long roomId);
}
