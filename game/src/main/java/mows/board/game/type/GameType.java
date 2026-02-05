package mows.board.game.type;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum GameType {
    YACHT("야추 다이스", 2, 2),
    GOMOKU("오목", 2, 2),
    ONECARD("원카드", 2 ,4),
    BLACKJACK("블랙잭", 1, 4),
    COCKROACH_POKER("바퀴벌레 포커", 2, 6),
    NO_THANKS("노땡스!", 3, 7),
    LEXIO("렉시오", 3, 5),
    RUMMIKUB("루미큐브", 2, 4),
    DALMUTI("달무티", 4, 8);

    private final String description;
    private final int minPlayers;
    private final int maxPlayers;
}
