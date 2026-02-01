package mows.board.game.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import mows.board.game.entity.User;
import mows.board.game.entity.UserStat;
import mows.board.game.type.GameType;

public interface UserStatRepository extends JpaRepository<UserStat, Long> {
    Optional<UserStat> findByUserAndGameType(User user, GameType gameType);
    boolean existsByUserAndGameType(User user, GameType gameType);
    Optional<List<UserStat>> findAllByUser(User user);
}
