package mows.board.game.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import mows.board.game.entity.YachtGameLog;

public interface YachtGameLogRepository extends MongoRepository<YachtGameLog, String> {
    List<YachtGameLog> findByGameIdOrderByTimestampAsc(Long gameId);
}
