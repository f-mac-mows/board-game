package mows.board.game.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import mows.board.game.entity.User;
import mows.board.game.entity.UserAsset;

public interface UserAssetRepository extends JpaRepository<UserAsset, Long> {
    Optional<UserAsset> findByUser(User user);
    Optional<UserAsset> findByUserId(Long userId);
    boolean existsByUser(User user);
}
