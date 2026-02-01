package mows.board.game.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import mows.board.game.entity.Quest;

public interface QuestRepository extends JpaRepository<Quest, Long> {
    @Query(value = "SELECT * FROM quest ORDER BY RANDOM() LIMIT :count", nativeQuery = true)
    List<Quest> findRandomQuests(@Param("count") int count);
}
