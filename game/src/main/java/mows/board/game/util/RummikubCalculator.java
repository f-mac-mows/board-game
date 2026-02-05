package mows.board.game.util;

import mows.board.game.rummikub.RummikubTile;
import mows.board.game.rummikub.TileColor;

import java.util.*;

public class RummikubCalculator {

    public static List<RummikubTile> generateInitialTiles() {
        List<RummikubTile> tiles = new ArrayList<>();
        int idCounter = 1;

        // 1. 일반 숫자 타일 생성 (4색 x 1~13 x 2세트 = 104장)
        TileColor[] colors = {TileColor.RED, TileColor.BLUE, TileColor.YELLOW, TileColor.BLACK};
        
        for (int set = 0; set < 2; set++) {
            for (TileColor color : colors) {
                for (int num = 1; num <= 13; num++) {
                    tiles.add(RummikubTile.builder()
                            .id(idCounter++)
                            .number(num)
                            .color(color)
                            .build());
                }
            }
        }

        // 2. 조커 타일 생성 (2장)
        for (int i = 0; i < 2; i++) {
            tiles.add(RummikubTile.builder()
                    .id(idCounter++)
                    .number(0)
                    .color(TileColor.JOKER)
                    .build());
        }

        // 3. 무작위로 섞기
        Collections.shuffle(tiles);
        
        return tiles;
    }
    
    /**
     * 바닥에 놓인 전체 세트들의 총점 계산 (등록 30점 체크용)
     */
    public static int calculateTotalScore(List<List<RummikubTile>> table) {
        return table.stream()
                .mapToInt(RummikubCalculator::calculateSetScore)
                .sum();
    }

    /**
     * 단일 세트의 점수 계산 (조커 포함)
     */
    public static int calculateSetScore(List<RummikubTile> set) {
        if (set == null || set.isEmpty()) return 0;

        // 그룹(숫자 동일)인지 연속(숫자 증가)인지 판단
        if (isGroup(set)) {
            // 그룹이면 조커가 아닌 타일의 숫자가 곧 모든 타일의 점수
            int num = set.stream()
                    .filter(t -> !t.isJoker())
                    .findFirst()
                    .map(RummikubTile::getNumber)
                    .orElse(0);
            return num * set.size();
        } else {
            // 연속이면 가장 작은 숫자부터 위치에 따라 합산
            return calculateRunScore(set);
        }
    }

    /**
     * 연속(Run) 세트의 점수 계산 (조커 추론 포함)
     */
    private static int calculateRunScore(List<RummikubTile> set) {
        // 조커가 섞여 있어도 '연속'은 정렬했을 때 숫자가 명확히 보입니다.
        // 예: [빨4, 조커, 빨6] -> 조커는 5로 계산
        List<RummikubTile> nonJokers = set.stream()
                .filter(t -> !t.isJoker())
                .sorted(Comparator.comparingInt(RummikubTile::getNumber))
                .toList();

        if (nonJokers.isEmpty()) return 0;

        // 조커가 어디에 있든, 연속된 숫자의 합은 
        // (가장 작은 타일의 값 - 앞의 조커 개수)부터 시작하는 등차수열의 합과 같습니다.
        int firstTileNum = nonJokers.get(0).getNumber();
        int firstTileIdx = 0;

        // 실제 리스트에서 첫 번째 nonJoker 타일의 인덱스를 찾아 시작 숫자 역산
        for (int i = 0; i < set.size(); i++) {
            if (!set.get(i).isJoker()) {
                firstTileIdx = i;
                break;
            }
        }
        
        int startNum = firstTileNum - firstTileIdx;
        int total = 0;
        for (int i = 0; i < set.size(); i++) {
            total += (startNum + i);
        }
        return total;
    }

    private static boolean isGroup(List<RummikubTile> set) {
        return set.stream()
                .filter(t -> !t.isJoker())
                .map(RummikubTile::getNumber)
                .distinct()
                .count() == 1;
    }
}