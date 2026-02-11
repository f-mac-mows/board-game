package mows.board.game.rummikub;

import mows.board.game.rummikub.entity.RummikubBoardTile;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class RummikubValidator {

    /**
     * 바닥 전체 검증
     */
    public boolean validateTable(List<RummikubBoardTile> allTiles) {
        if (allTiles == null || allTiles.isEmpty()) return false;

        Map<Long, List<RummikubBoardTile>> groupedSets = allTiles.stream()
                .collect(Collectors.groupingBy(RummikubBoardTile::getSetId));

        return groupedSets.values().stream().allMatch(this::isValidSet);
    }

    /**
     * [누락 수정] 단일 세트 유효성 검사 (Service 및 내부에서 사용)
     */
    public boolean isValidSet(List<RummikubBoardTile> set) {
        if (set == null || set.isEmpty()) return false;
        return isValidParsedSet(parseAndSort(set));
    }

    /**
     * 첫 등록(Initial Meld) 30점 검증
     */
    public boolean validateInitialMeld(List<RummikubBoardTile> allTiles, Set<Integer> existingBoardTileIds) {
        Map<Long, List<RummikubBoardTile>> groupedSets = allTiles.stream()
                .collect(Collectors.groupingBy(RummikubBoardTile::getSetId));

        int myNewMeldScore = 0;

        for (List<RummikubBoardTile> set : groupedSets.values()) {
            // 핵심: 해당 세트가 100% 새 타일로만 구성되었는지 확인 (빌려쓰기 방지)
            boolean isPureNewSet = set.stream()
                    .allMatch(tile -> !existingBoardTileIds.contains(tile.getTileId()));

            if (isPureNewSet) {
                List<ParsedTile> parsed = parseAndSort(set);
                if (!isValidParsedSet(parsed)) return false;
                myNewMeldScore += calculateParsedSetScore(parsed);
            }
        }
        return myNewMeldScore >= 30;
    }

    private boolean isValidParsedSet(List<ParsedTile> parsed) {
        if (parsed.size() < 3) return false;
        return isValidGroup(parsed) || isValidRun(parsed);
    }

    private boolean isValidGroup(List<ParsedTile> set) {
        if (set.size() < 3 || set.size() > 4) return false;
        List<ParsedTile> nonJokers = set.stream().filter(t -> !t.isJoker()).toList();
        if (nonJokers.isEmpty()) return true;

        int targetNum = nonJokers.get(0).getNumber();
        boolean sameNum = nonJokers.stream().allMatch(t -> t.getNumber() == targetNum);
        boolean diffColor = nonJokers.stream().map(ParsedTile::getColor).distinct().count() == nonJokers.size();

        return sameNum && diffColor;
    }

    private boolean isValidRun(List<ParsedTile> set) {
        List<ParsedTile> nonJokers = set.stream().filter(t -> !t.isJoker()).toList();
        if (nonJokers.isEmpty()) return true;

        String color = nonJokers.get(0).getColor();
        if (!nonJokers.stream().allMatch(t -> t.getColor().equals(color))) return false;

        // 인덱스 기반 연속성 검증
        int firstNonJokerIdx = getFirstNonJokerIndex(set);
        int firstNum = set.get(firstNonJokerIdx).getNumber();

        for (int i = 0; i < set.size(); i++) {
            if (!set.get(i).isJoker()) {
                if (set.get(i).getNumber() - firstNum != (i - firstNonJokerIdx)) return false;
            }
        }

        return checkRunRange(set);
    }

    private int calculateParsedSetScore(List<ParsedTile> parsed) {
        if (isValidGroup(parsed)) {
            return parsed.stream()
                    .filter(t -> !t.isJoker())
                    .findFirst()
                    .map(t -> t.getNumber() * parsed.size())
                    .orElse(0);
        } else {
            return calculateRunScore(parsed);
        }
    }

    private int calculateRunScore(List<ParsedTile> parsed) {
        int firstNonJokerIdx = getFirstNonJokerIndex(parsed);
        if (firstNonJokerIdx == -1) return 0;

        int startNum = parsed.get(firstNonJokerIdx).getNumber() - firstNonJokerIdx;
        int sum = 0;
        for (int i = 0; i < parsed.size(); i++) {
            sum += (startNum + i);
        }
        return sum;
    }

    private boolean checkRunRange(List<ParsedTile> sortedSet) {
        int idx = getFirstNonJokerIndex(sortedSet);
        if (idx == -1) return true;
        
        int startNum = sortedSet.get(idx).getNumber() - idx;
        int endNum = startNum + sortedSet.size() - 1;
        return startNum >= 1 && endNum <= 13;
    }

    /**
     * 중복 로직 분리: 첫 번째 비조커 인덱스 찾기
     */
    private int getFirstNonJokerIndex(List<ParsedTile> list) {
        for (int i = 0; i < list.size(); i++) {
            if (!list.get(i).isJoker()) return i;
        }
        return -1;
    }

    private List<ParsedTile> parseAndSort(List<RummikubBoardTile> set) {
        return set.stream()
                .sorted(Comparator.comparingDouble(RummikubBoardTile::getX))
                .map(t -> ParsedTile.from(t.getTileValue()))
                .collect(Collectors.toList());
    }
}