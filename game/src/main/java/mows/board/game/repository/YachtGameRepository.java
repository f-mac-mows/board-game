package mows.board.game.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import mows.board.game.entity.YachtGame;
import mows.board.game.type.GameStatus;

public interface YachtGameRepository extends JpaRepository<YachtGame, Long> {
    Optional<YachtGame> findByGameRoomId(Long roomId);
    Optional<YachtGame> findByGameRoomIdAndStatus(Long roomId, GameStatus status);
}