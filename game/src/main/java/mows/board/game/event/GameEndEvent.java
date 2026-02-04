package mows.board.game.event;

import mows.board.game.type.GameType;

public record GameEndEvent(Long userId, GameType gameType, String result) {}