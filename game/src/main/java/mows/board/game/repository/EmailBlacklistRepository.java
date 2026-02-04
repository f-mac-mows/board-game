package mows.board.game.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import mows.board.game.entity.EmailBlacklist;

public interface EmailBlacklistRepository extends JpaRepository<EmailBlacklist, Long> {
    boolean existsByEmail(String email);

}
