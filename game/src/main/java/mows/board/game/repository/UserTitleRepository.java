package mows.board.game.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import mows.board.game.entity.Title;
import mows.board.game.entity.User;
import mows.board.game.entity.UserTitle;

public interface UserTitleRepository extends JpaRepository<UserTitle, Long> {
    @Query("SELECT ut FROM UserTitle ut JOIN FETCH ut.title " +
           "WHERE ut.user.id = :userId AND ut.isEquipped = true")
    Optional<UserTitle> findEquippedTitleByUserId(@Param("userId") Long userId);

    List<UserTitle> findAllByUserId(Long userId);

    @Query("SELECT ut FROM UserTitle ut JOIN FETCH ut.title t " + 
       "WHERE ut.user.id = :userId AND t.code = :titleCode")
    Optional<UserTitle> findByUserIdAndTitleCode(Long userId, String titleCode);

    List<UserTitle> findAllByUserIdAndIsEquippedTrue(Long userId);
    
    boolean existsByUserAndTitle(User user, Title title);
}
