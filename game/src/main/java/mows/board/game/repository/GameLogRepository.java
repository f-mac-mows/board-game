package mows.board.game.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import mows.board.game.entity.BaseGameLog;
import mows.board.game.entity.YachtGameLog;
import mows.board.game.type.GameType;

@Repository
public interface GameLogRepository extends MongoRepository<BaseGameLog, String> {
    Optional<YachtGameLog> findTopByGameTypeAndGameIdOrderByTimestampDesc(GameType gameType, Long gameId);
    List<BaseGameLog> findByGameTypeAndGameIdOrderByTimestampAsc(GameType gameType, Long gameId);
}
