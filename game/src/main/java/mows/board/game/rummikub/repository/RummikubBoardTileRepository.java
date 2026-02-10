package mows.board.game.rummikub.repository;

import mows.board.game.rummikub.entity.RummikubBoardTile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RummikubBoardTileRepository extends JpaRepository<RummikubBoardTile, Long> {
    
    // 특정 게임의 모든 바닥 타일 조회 (좌표 순 정렬 필요 없음, setId로 그룹화할 것이므로)
    List<RummikubBoardTile> findByGameId(Long gameId);

    // 턴 제출 시 기존 바닥 타일을 효율적으로 비우기 위함
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM RummikubBoardTile b WHERE b.game.id = :gameId")
    void deleteByGameId(@Param("gameId") Long gameId);

    /**
     * 타일 개별 좌표 및 setId 업데이트
     */
    @Modifying
    @Query("UPDATE RummikubBoardTile b SET b.x = :x, b.y = :y, b.setId = :setId " +
           "WHERE b.game.id = :gameId AND b.tileId = :tileId")
    void updateTileLocation(@Param("gameId") Long gameId, 
                            @Param("tileId") Integer tileId, 
                            @Param("x") Double x, 
                            @Param("y") Double y,
                            @Param("setId") Long setId);
}