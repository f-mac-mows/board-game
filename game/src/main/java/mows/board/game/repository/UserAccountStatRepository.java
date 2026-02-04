package mows.board.game.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import mows.board.game.entity.User;
import mows.board.game.entity.UserAccountStat;

public interface UserAccountStatRepository extends JpaRepository<UserAccountStat, Long> {
    Optional<UserAccountStat> findByUser (User user);
    boolean existsByUser(User user);

    // 통합 레벨 랭킹 TOP 100
    List<UserAccountStat> findTop100ByOrderByLevelDescExpDesc();
}
