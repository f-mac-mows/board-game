package mows.board.game.dto;

import lombok.Builder;

@Builder
public record RankingResponse(
    int rank,
    String nickname,
    String title,
    long score
) {}
