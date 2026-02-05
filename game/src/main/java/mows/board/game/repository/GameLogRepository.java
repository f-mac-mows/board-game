package mows.board.game.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import mows.board.game.entity.BaseGameLog;
import mows.board.game.entity.YachtGameLog;
import mows.board.game.type.GameType;

@Repository
public interface GameLogRepository extends MongoRepository<BaseGameLog, String> {
    Optional<YachtGameLog> findTopByGameTypeAndGameIdOrderByTimestampDesc(GameType gameType, Long gameId);
    // 인피니티 스크롤용: 특정 ID보다 작은(과거) 로그를 최신순으로 조회
    List<BaseGameLog> findByGameTypeAndGameIdAndIdGreaterThanOrderByIdAsc(
        GameType gameType, Long gameId, String id, Pageable pageable);

    // 초기 로딩용: 최신 로그 N개 조회
    List<BaseGameLog> findByGameTypeAndGameIdOrderByIdAsc(
        GameType gameType, Long gameId, Pageable pageable);

    List<BaseGameLog> findByGameTypeAndGameIdOrderByIdAsc(GameType gameType, Long gameId);
}
