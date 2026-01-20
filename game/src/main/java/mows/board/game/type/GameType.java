package mows.board.game.type;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum GameType {
    YACHT("야추 다이스", 2, 2),
    GOMOKU("오목", 2, 2),
    ONECARD("원카드", 2 ,4),
    BLACKJACK("블랙잭", 2, 4);

    private final String description;
    private final int minPlayers;
    private final int maxPlayers;
}
