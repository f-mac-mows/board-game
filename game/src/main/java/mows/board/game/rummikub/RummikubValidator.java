package mows.board.game.rummikub;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

@Component
public class RummikubValidator {

    public boolean validateTable(List<List<RummikubTile>> table) {
        // 모든 세트가 유효해야 통과
        return table.stream().allMatch(this::isValidSet);
    }

    private boolean isValidSet(List<RummikubTile> set) {
        // 1. 최소 3장 이상이어야 함
        if (set == null || set.size() < 3) return false;

        // 2. 그룹(Group)이거나 연속(Run)이어야 함
        return isValidGroup(set) || isValidRun(set);
    }

    // 그룹 검증: 숫자는 같고 색상은 모두 다름 (최대 4장)
    private boolean isValidGroup(List<RummikubTile> set) {
        if (set.size() > 4) return false;

        List<RummikubTile> nonJokers = set.stream()
                .filter(t -> !t.isJoker())
                .toList();

        if (nonJokers.isEmpty()) return true; // 조커만 있는 경우는 사실상 없으나 true

        // 규칙 1: 숫자가 모두 같아야 함
        int targetNumber = nonJokers.get(0).getNumber();
        boolean allSameNumber = nonJokers.stream().allMatch(t -> t.getNumber() == targetNumber);

        // 규칙 2: 색상이 중복되면 안 됨
        boolean allDifferentColors = nonJokers.stream()
                .map(RummikubTile::getColor)
                .distinct()
                .count() == nonJokers.size();

        return allSameNumber && allDifferentColors;
    }

    // 연속 검증: 색상은 같고 숫자가 1씩 차이 나며 연속됨
    private boolean isValidRun(List<RummikubTile> set) {
        List<RummikubTile> nonJokers = set.stream()
                .filter(t -> !t.isJoker())
                .sorted(Comparator.comparingInt(RummikubTile::getNumber))
                .toList();

        if (nonJokers.isEmpty()) return true;

        // 규칙 1: 색상이 모두 같아야 함
        TileColor targetColor = nonJokers.get(0).getColor();
        if (!nonJokers.stream().allMatch(t -> t.getColor() == targetColor)) return false;

        // 규칙 2: 조커를 활용한 연속성 체크
        int jokerCount = (int) set.stream().filter(RummikubTile::isJoker).count();
        
        for (int i = 0; i < nonJokers.size() - 1; i++) {
            int currentNum = nonJokers.get(i).getNumber();
            int nextNum = nonJokers.get(i + 1).getNumber();
            int diff = nextNum - currentNum;

            if (diff == 0) return false; // 같은 숫자가 있으면 연속이 아님
            
            // 필요한 조커의 개수는 (숫자 차이 - 1)
            // 예: 4와 6 사이에는 5(조커 1개)가 필요함. diff(2) - 1 = 1.
            jokerCount -= (diff - 1);
        }

        return jokerCount >= 0; // 조커가 부족하지 않으면 성공
    }

    public int calculateMeldScore(List<List<RummikubTile>> newlyPlacedSets) {
        int totalScore = 0;
        for (List<RummikubTile> set : newlyPlacedSets) {
            totalScore += set.stream().mapToInt(t -> {
                if (t.isJoker()) {
                    // 조커 점수 계산: 실제 대체하고 있는 숫자를 알아내야 하지만, 
                    // 통상적으로 연속인 경우 앞뒤 숫자로 추론하거나 그룹인 경우 해당 숫자로 계산합니다.
                    return inferJokerValue(set, t);
                }
                return t.getNumber();
            }).sum();
        }
        return totalScore;
    }

    // 조커의 실제 가치 추론 (단순화된 예시)
    private int inferJokerValue(List<RummikubTile> set, RummikubTile joker) {
        // 그룹인 경우: 조커가 아닌 타일의 숫자를 따라감
        Optional<RummikubTile> normalTile = set.stream().filter(t -> !t.isJoker()).findFirst();
        return normalTile.map(RummikubTile::getNumber).orElse(0);
    }
}
