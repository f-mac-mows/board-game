package mows.board.game.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import mows.board.game.entity.GameHistory;

public interface GameHistoryRepository extends MongoRepository<GameHistory, String> {
    List<GameHistory> findTop10ByPlayerIdsContainingOrderByCreatedAtDesc(Long userId);
}
