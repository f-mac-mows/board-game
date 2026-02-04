package mows.board.game.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import mows.board.game.entity.GameMaster;
import mows.board.game.type.GameType;

public interface GameMasterRepository extends JpaRepository<GameMaster, GameType> {
}
