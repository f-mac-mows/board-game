package mows.board.game.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import mows.board.game.entity.UserAchievement;

public interface UserAchievementRepository extends JpaRepository<UserAchievement, Long>{
    @Query("SELECT ua FROM UserAchievement ua JOIN FETCH ua.achievement a " +
        "WHERE ua.user.id = :userId AND a.code = :code")
    Optional<UserAchievement> findByUserIdAndAchievementCode(Long userId, String code);

    @Query("SELECT ua FROM UserAchievement ua JOIN FETCH ua.achievement " +
           "WHERE ua.user.id = :userId")
    List<UserAchievement> findAllByUserIdWithAchievement(Long userId);
}
