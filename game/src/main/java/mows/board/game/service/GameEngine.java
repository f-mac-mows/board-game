package mows.board.game.service;

import java.util.List;

import mows.board.game.entity.GameRoom;
import mows.board.game.type.GameType;

public interface GameEngine {
    GameType getSupportedGameType();
    Long startGame(GameRoom room, List<String> participants);
}
