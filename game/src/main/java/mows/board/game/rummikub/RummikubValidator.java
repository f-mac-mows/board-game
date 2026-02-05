package mows.board.game.rummikub;

import org.springframework.stereotype.Component;
import java.util.Comparator;
import java.util.List;

@Component
public class RummikubValidator {

    public boolean validateTable(List<List<RummikubTile>> table) {
        return table.stream().allMatch(this::isValidSet);
    }

    public boolean isValidSet(List<RummikubTile> set) {
        if (set == null || set.size() < 3) return false;
        return isValidGroup(set) || isValidRun(set);
    }

    private boolean isValidGroup(List<RummikubTile> set) {
        if (set.size() > 4) return false;
        List<RummikubTile> nonJokers = set.stream().filter(t -> !t.isJoker()).toList();
        if (nonJokers.isEmpty()) return true;

        int targetNumber = nonJokers.get(0).getNumber();
        boolean allSameNumber = nonJokers.stream().allMatch(t -> t.getNumber() == targetNumber);
        boolean allDifferentColors = nonJokers.stream()
                .map(RummikubTile::getColor).distinct().count() == nonJokers.size();

        return allSameNumber && allDifferentColors;
    }

    private boolean isValidRun(List<RummikubTile> set) {
        List<RummikubTile> nonJokers = set.stream()
                .filter(t -> !t.isJoker())
                .sorted(Comparator.comparingInt(RummikubTile::getNumber))
                .toList();

        if (nonJokers.isEmpty()) return true;

        TileColor targetColor = nonJokers.get(0).getColor();
        if (!nonJokers.stream().allMatch(t -> t.getColor() == targetColor)) return false;

        int jokerCount = (int) set.stream().filter(RummikubTile::isJoker).count();
        int firstNonJokerIdx = -1;

        for (int i = 0; i < set.size(); i++) {
            if (!set.get(i).isJoker()) {
                if (firstNonJokerIdx == -1) firstNonJokerIdx = i;
            }
        }

        // 연속성 및 조커 부족 여부 체크
        for (int i = 0; i < nonJokers.size() - 1; i++) {
            int diff = nonJokers.get(i + 1).getNumber() - nonJokers.get(i).getNumber();
            if (diff <= 0) return false; 
            jokerCount -= (diff - 1);
        }

        // 숫자 범위 체크 (1~13)
        int startNum = nonJokers.get(0).getNumber() - firstNonJokerIdx;
        int endNum = startNum + set.size() - 1;

        return jokerCount >= 0 && startNum >= 1 && endNum <= 13;
    }

    public int calculateMeldScore(List<List<RummikubTile>> sets) {
        return sets.stream().mapToInt(this::calculateSetScore).sum();
    }

    private int calculateSetScore(List<RummikubTile> set) {
        if (isValidGroup(set)) {
            int num = set.stream().filter(t -> !t.isJoker()).findFirst().map(RummikubTile::getNumber).orElse(0);
            return num * set.size();
        } else if (isValidRun(set)) {
            int firstNonJokerIdx = 0;
            for (int i = 0; i < set.size(); i++) {
                if (!set.get(i).isJoker()) { firstNonJokerIdx = i; break; }
            }
            int startNum = set.get(firstNonJokerIdx).getNumber() - firstNonJokerIdx;
            return (set.size() * (2 * startNum + set.size() - 1)) / 2;
        }
        return 0;
    }
}