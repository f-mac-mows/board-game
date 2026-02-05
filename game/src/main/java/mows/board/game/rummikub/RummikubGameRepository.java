package mows.board.game.rummikub;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RummikubGameRepository extends JpaRepository<RummikubGame, Long> {
    // roomId(PK)를 통해 게임 상세 정보를 페치 조인으로 가져옵니다.
    @Query("SELECT g FROM RummikubGame g " +
           "LEFT JOIN FETCH g.players " +
           "LEFT JOIN FETCH g.tableSets " +
           "WHERE g.roomId = :roomId")
    Optional<RummikubGame> findGameDetail(@Param("roomId") Long roomId);
}
