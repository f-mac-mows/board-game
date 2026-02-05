package mows.board.game.rummikub;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RummikubTableSetRepository extends JpaRepository<RummikubTableSet, Long> {
    
    // 특정 게임의 모든 바닥 세트를 순서대로 가져옵니다.
    List<RummikubTableSet> findAllByGameRoomIdOrderBySetOrderAsc(Long roomId);

    // 갱신을 위해 기존 바닥 세트들을 일괄 삭제합니다.
    void deleteAllByGameRoomId(Long roomId);
}
