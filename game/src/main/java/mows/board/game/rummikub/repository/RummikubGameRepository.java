package mows.board.game.rummikub.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import mows.board.game.rummikub.entity.RummikubGame;

public interface RummikubGameRepository extends JpaRepository<RummikubGame, Long> {

    @Query("SELECT g FROM RummikubGame g " +
       "LEFT JOIN FETCH g.players " + // 하나만 남김
       "WHERE g.gameRoom.id = :roomId")
    Optional<RummikubGame> findGameDetail(@Param("roomId") Long roomId);
}
