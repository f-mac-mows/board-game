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
     * 🔥 [추가] 첫 등록(Initial Meld) 30점 검증
     * @param allTiles 현재 제출된 전체 바닥 타일
     * @param existingBoardTileIds 제출 전 이미 바닥에 존재했던 타일 ID 목록
     */
    public boolean validateInitialMeld(List<RummikubBoardTile> allTiles, Set<Integer> existingBoardTileIds) {
        Map<Long, List<RummikubBoardTile>> groupedSets = allTiles.stream()
                .collect(Collectors.groupingBy(RummikubBoardTile::getSetId));

        int newMeldScore = 0;

        for (List<RummikubBoardTile> set : groupedSets.values()) {
            // 해당 세트에 '새로 내려놓은 타일(기존 바닥에 없던 것)'이 하나라도 포함되어 있는지 확인
            boolean hasNewTile = set.stream()
                    .anyMatch(tile -> !existingBoardTileIds.contains(tile.getTileId()));

            if (hasNewTile) {
                // 이 세트 자체가 유효한지 확인 후 점수 합산
                if (!isValidSet(set)) return false;
                newMeldScore += calculateSetScore(set);
            }
        }

        return newMeldScore >= 30;
    }

    public boolean isValidSet(List<RummikubBoardTile> set) {
        if (set.size() < 3) return false;

        List<ParsedTile> sortedParsedTiles = set.stream()
                .sorted(Comparator.comparingDouble(RummikubBoardTile::getX))
                .map(t -> ParsedTile.from(t.getTileValue()))
                .toList();

        return isValidGroup(sortedParsedTiles) || isValidRun(sortedParsedTiles);
    }

    /**
     * 세트 점수 계산 (조커 포함)
     */
    private int calculateSetScore(List<RummikubBoardTile> set) {
        List<ParsedTile> parsed = set.stream()
                .sorted(Comparator.comparingDouble(RummikubBoardTile::getX))
                .map(t -> ParsedTile.from(t.getTileValue()))
                .toList();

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
        int sum = 0;
        for (int i = 0; i < parsed.size(); i++) {
            sum += (startNum + i);
        }
        return sum;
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
}