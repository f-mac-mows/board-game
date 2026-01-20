package mows.board.game.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import mows.board.game.entity.YachtGame;

public interface YachtGameRepository extends JpaRepository<YachtGame, Long> {
    Optional<YachtGame> findByGameRoomId(Long roomId);
}