package mows.board.game.event;

import org.springframework.lang.NonNull;

import mows.board.game.type.GameType;

public record GameEndEvent(@NonNull Long userId, GameType gameType, String result) {}