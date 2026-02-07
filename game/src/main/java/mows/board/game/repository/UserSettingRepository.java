package mows.board.game.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import mows.board.game.entity.User;
import mows.board.game.entity.UserSetting;

public interface UserSettingRepository extends JpaRepository<UserSetting, Long> {
    // 특정 유저의 설정을 가져오는 쿼리
    Optional<UserSetting> findByUser(User user);
    
    // 이메일로 바로 찾고 싶을 때 유용한 쿼리
    Optional<UserSetting> findByUserEmail(String email);

    boolean existsByUser(User user);
}
