package mows.board.game.util;

import mows.board.game.rummikub.RummikubTile;
import mows.board.game.rummikub.TileColor; // 이미 정의된 Enum이 있다면 사용, 없다면 String으로 대체 가능

import java.util.*;

public class RummikubCalculator {

    /**
     * 초기 타일 뭉치 생성 (106장)
     */
    public static List<RummikubTile> generateInitialTiles() {
        List<RummikubTile> tiles = new ArrayList<>();
        int idCounter = 1;

        // 1. 일반 숫자 타일 생성 (RED, BLUE, YELLOW, BLACK)
        // 만약 Enum이 없다면 String[] colors = {"RED", "BLUE", "YELLOW", "BLACK"}; 로 변경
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
        // 조커는 보통 색상이 없거나 별도 타입이지만, 시스템 일관성을 위해 JOKER 컬러와 0번 부여
        for (int i = 0; i < 2; i++) {
            tiles.add(RummikubTile.builder()
                    .id(idCounter++)
                    .number(0)
                    .color(TileColor.JOKER)
                    .build());
        }

        Collections.shuffle(tiles);
        return tiles;
    }

    /**
     * 30점 룰 체크를 위한 단일 세트 점수 계산
     */
    public static int calculateSetScore(List<RummikubTile> set) {
        if (set == null || set.isEmpty()) return 0;

        // 조커를 제외한 타일들 추출
        List<RummikubTile> nonJokers = set.stream()
                .filter(t -> t.getNumber() > 0)
                .toList();

        if (nonJokers.isEmpty()) return 0; // 모두 조커인 경우 (실제 게임서 불가)

        // 그룹(Group: 숫자가 모두 같음)인지 확인
        boolean isGroup = nonJokers.stream()
                .allMatch(t -> t.getNumber() == nonJokers.get(0).getNumber());

        if (isGroup) {
            // 그룹 점수: (조커 포함 전체 개수) * (타일 숫자)
            return set.size() * nonJokers.get(0).getNumber();
        } else {
            // 연속(Run) 점수: 시작 숫자 역산하여 합산
            return calculateRunScore(set);
        }
    }

    private static int calculateRunScore(List<RummikubTile> set) {
        // 좌표 정렬이 되어있다고 가정 (Service에서 Validator를 거쳐 정렬된 리스트를 넘겨줌)
        int firstNonJokerNum = -1;
        int firstNonJokerIdx = -1;

        for (int i = 0; i < set.size(); i++) {
            if (set.get(i).getNumber() > 0) {
                firstNonJokerNum = set.get(i).getNumber();
                firstNonJokerIdx = i;
                break;
            }
        }

        // 시작 숫자 역산 (예: [J, J, RED_5] 이면 5 - 2 = 3부터 시작)
        int startNum = firstNonJokerNum - firstNonJokerIdx;
        int total = 0;
        for (int i = 0; i < set.size(); i++) {
            total += (startNum + i);
        }
        return total;
    }
}