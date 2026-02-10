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
     * 첫 등록(Initial Meld) 30점 검증
     */
    public boolean validateInitialMeld(List<RummikubBoardTile> allTiles, Set<Integer> existingBoardTileIds) {
        Map<Long, List<RummikubBoardTile>> groupedSets = allTiles.stream()
                .collect(Collectors.groupingBy(RummikubBoardTile::getSetId));

        int newMeldScore = 0;

        for (List<RummikubBoardTile> set : groupedSets.values()) {
            boolean hasNewTile = set.stream()
                    .anyMatch(tile -> !existingBoardTileIds.contains(tile.getTileId()));

            if (hasNewTile) {
                // 파싱된 데이터를 재사용하기 위해 직접 넘겨줌
                List<ParsedTile> parsed = parseAndSort(set);
                if (!isValidParsedSet(parsed)) return false;
                newMeldScore += calculateParsedSetScore(parsed);
            }
        }

        return newMeldScore >= 30;
    }

    public boolean isValidSet(List<RummikubBoardTile> set) {
        return isValidParsedSet(parseAndSort(set));
    }

    /**
     * 내부 로직용: 이미 파싱/정렬된 리스트로 검증
     */
    private boolean isValidParsedSet(List<ParsedTile> parsed) {
        if (parsed.size() < 3) return false;
        return isValidGroup(parsed) || isValidRun(parsed);
    }

    /**
     * 세트 점수 계산 (이미 파싱된 데이터 사용)
     */
    private int calculateParsedSetScore(List<ParsedTile> parsed) {
        if (isValidGroup(parsed)) {
            ParsedTile nonJoker = parsed.stream().filter(t -> !t.isJoker()).findFirst().orElseThrow();
            return nonJoker.getNumber() * parsed.size();
        } else if (isValidRun(parsed)) {
            return calculateRunScore(parsed);
        }
        return 0;
    }

    private int calculateRunScore(List<ParsedTile> parsed) {
        int firstNonJokerIdx = -1;
        int firstNonJokerNum = -1;
        for (int i = 0; i < parsed.size(); i++) {
            if (!parsed.get(i).isJoker()) {
                firstNonJokerIdx = i;
                firstNonJokerNum = parsed.get(i).getNumber();
                break;
            }
        }
        if (firstNonJokerNum == -1) return 0;

        int startNum = firstNonJokerNum - firstNonJokerIdx;
        int endNum = startNum + parsed.size() - 1;
        
        // 등차수열의 합: (첫항 + 끝항) * 항수 / 2
        return (startNum + endNum) * parsed.size() / 2;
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

        // 조커 포함 연속성 검증
        for (int i = 0; i < set.size() - 1; i++) {
            for (int j = i + 1; j < set.size(); j++) {
                ParsedTile current = set.get(i);
                ParsedTile next = set.get(j);
                if (!current.isJoker() && !next.isJoker()) {
                    if (next.getNumber() - current.getNumber() != (j - i)) return false;
                }
            }
        }
        return checkRunRange(set);
    }

    private boolean checkRunRange(List<ParsedTile> sortedSet) {
        int firstNonJokerIdx = -1;
        int firstNonJokerNum = -1;
        for (int i = 0; i < sortedSet.size(); i++) {
            if (!sortedSet.get(i).isJoker()) {
                firstNonJokerIdx = i;
                firstNonJokerNum = sortedSet.get(i).getNumber();
                break;
            }
        }
        if (firstNonJokerNum == -1) return true;

        int startNum = firstNonJokerNum - firstNonJokerIdx;
        int endNum = startNum + sortedSet.size() - 1;
        return startNum >= 1 && endNum <= 13;
    }

    /**
     * 공통 로직: 정렬 및 파싱
     */
    private List<ParsedTile> parseAndSort(List<RummikubBoardTile> set) {
        return set.stream()
                .sorted(Comparator.comparingDouble(RummikubBoardTile::getX))
                .map(t -> ParsedTile.from(t.getTileValue()))
                .collect(Collectors.toList());
    }
}