package mows.board.game.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import mows.board.game.entity.Title;

public interface TitleRepository extends JpaRepository<Title, Long> {
    Optional<Title> findByCode(String code);
}
