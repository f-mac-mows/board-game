package mows.board.game.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import mows.board.game.entity.UserQuest;

public interface UserQuestRepository extends JpaRepository<UserQuest, Long> {
    // 유저의 오늘 날짜 진행 중인 퀘스트 목록
    List<UserQuest> findAllByUserIdAndAssignedDate(Long userId, LocalDate date);

    // 특정 퀘스트 보상 수령 확인용
    Optional<UserQuest> findByUserIdAndQuestIdAndAssignedDate(Long userId, Long questId, LocalDate date);
}
