package mows.board.game.dto;

import lombok.Builder;
import lombok.Getter;
import mows.board.game.entity.YachtScoreCard;

@Getter
@Builder
public class ScoreCardResponse {
    private String nickname;
    private Integer ones;
    private Integer twos;
    private Integer threes;
    private Integer fours;
    private Integer fives;
    private Integer sixes;
    private Integer choice;
    private Integer fourOfAKind;
    private Integer fullHouse;
    private Integer smallStraight;
    private Integer largeStraight;
    private Integer yacht;
    private int totalScore;

    public static ScoreCardResponse from(YachtScoreCard card) {
        return ScoreCardResponse.builder()
                .nickname(card.getNickname())
                .ones(card.getOnes())
                .twos(card.getTwos())
                .threes(card.getThrees())
                .fours(card.getFours())
                .fives(card.getFives())
                .sixes(card.getSixes())
                .choice(card.getChoice())
                .fourOfAKind(card.getFourOfAKind()) // DB 필드명 주의
                .fullHouse(card.getFullHouse())
                .smallStraight(card.getSmallStraight())
                .largeStraight(card.getLargeStraight())
                .yacht(card.getYacht())
                .totalScore(card.getTotalScore())
                .build();
    } 
}