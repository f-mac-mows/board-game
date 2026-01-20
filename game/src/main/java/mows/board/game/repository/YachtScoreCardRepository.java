package mows.board.game.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import mows.board.game.entity.YachtScoreCard;

public interface YachtScoreCardRepository extends JpaRepository<YachtScoreCard, Long> {
    Optional<YachtScoreCard> findByYachtGameIdAndNickname(Long gameId, String nickname);
    List<YachtScoreCard> findByYachtGameId(Long gameId);
}
