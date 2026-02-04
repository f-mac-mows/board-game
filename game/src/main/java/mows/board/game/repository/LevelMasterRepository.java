package mows.board.game.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import mows.board.game.entity.LevelMaster;
import mows.board.game.type.LevelType;

public interface LevelMasterRepository extends JpaRepository<LevelMaster, Integer> {
    List<LevelMaster> findByLevelTypeOrderByLevelAsc(LevelType type);
}
