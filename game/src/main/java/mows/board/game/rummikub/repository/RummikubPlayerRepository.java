package mows.board.game.rummikub.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import mows.board.game.rummikub.entity.RummikubPlayer;

public interface RummikubPlayerRepository extends JpaRepository<RummikubPlayer, Long> {
    /// 특정 게임 내에서 닉네임으로 플레이어를 찾습니다.
    Optional<RummikubPlayer> findByGameIdAndNickname(Long id, String nickname);
}
