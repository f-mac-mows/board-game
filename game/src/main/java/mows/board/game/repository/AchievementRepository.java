package mows.board.game.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import mows.board.game.entity.Achievement;

public interface AchievementRepository extends JpaRepository<Achievement, Long> {
    Optional<Achievement> findByCode(String code);
}
