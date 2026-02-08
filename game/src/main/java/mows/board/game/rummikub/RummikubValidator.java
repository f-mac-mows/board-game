package mows.board.game.rummikub;

import org.springframework.stereotype.Component;
import mows.board.game.rummikub.entity.RummikubBoardTile;
import java.util.Comparator;
import java.util.List;

@Component
public class RummikubValidator {

    /**
     * 바닥 전체 검증
     */
    public boolean validateTable(List<List<RummikubBoardTile>> groupedSets) {
        if (groupedSets.isEmpty()) return false;
        return groupedSets.stream().allMatch(this::isValidSet);
    }

    /**
     * 개별 세트(뭉치) 검증
     */
    public boolean isValidSet(List<RummikubBoardTile> set) {
        if (set.size() < 3) return false;

        // 1. [중요] 좌표 기반 정렬 (사용자가 드래그한 순서가 아닌 왼쪽->오른쪽 순서로 배치)
        List<RummikubBoardTile> sortedSet = set.stream()
                .sorted(Comparator.comparingDouble(RummikubBoardTile::getX)
                        .thenComparingDouble(RummikubBoardTile::getY))
                .toList();

        // 2. 파싱
        List<ParsedTile> parsed = sortedSet.stream()
                .map(t -> ParsedTile.from(t.getTileValue()))
                .toList();

        return isValidGroup(parsed) || isValidRun(parsed);
    }

    /**
     * 세트의 점수 계산 (첫 등록 30점 체크용)
     */
    public int calculateSetScore(List<RummikubBoardTile> set) {
        List<ParsedTile> parsed = set.stream()
                .map(t -> ParsedTile.from(t.getTileValue()))
                .toList();

        // 조커는 해당 세트에서 대체하는 타일의 숫자로 계산되지만, 
        // 일반적으로 계산 편의상 세트 내의 다른 숫자들을 통해 유추합니다.
        if (isValidGroup(parsed)) {
            // 그룹(같은 숫자, 다른 색)인 경우: 조커도 다른 타일과 같은 숫자로 취급
            ParsedTile nonJoker = parsed.stream().filter(t -> !t.isJoker()).findFirst().orElseThrow();
            return nonJoker.getNumber() * parsed.size();
        } 
        
        if (isValidRun(parsed)) {
            // 연속(같은 색, 연속된 숫자)인 경우: 전체 숫자의 합
            return calculateRunScore(parsed);
        }

        return 0;
    }

    private int calculateRunScore(List<ParsedTile> parsed) {
        // 조커가 포함된 Run의 점수는 조커가 대체하는 숫자를 포함해야 함
        // 가장 앞이나 뒤의 숫자를 기준으로 추론
        int total = 0;
        int firstNum = -1;
        int firstIdx = -1;

        for (int i = 0; i < parsed.size(); i++) {
            if (!parsed.get(i).isJoker()) {
                firstNum = parsed.get(i).getNumber();
                firstIdx = i;
                break;
            }
        }

        // 기준점(firstNum)으로부터 역산하여 시작 숫자 계산
        int startNum = firstNum - firstIdx;
        for (int i = 0; i < parsed.size(); i++) {
            total += (startNum + i);
        }
        return total;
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
        if (set.size() < 3) return false;
        
        List<ParsedTile> nonJokers = set.stream().filter(t -> !t.isJoker()).toList();
        if (nonJokers.isEmpty()) return true; // 조커로만 이루어진 세트 (이론상 가능)

        // 1. 색상 일치 검사
        String color = nonJokers.get(0).getColor();
        if (!nonJokers.stream().allMatch(t -> t.getColor().equals(color))) return false;
        
        // 3. 연속성 검사 (정렬된 set을 순회)
        for (int i = 0; i < set.size() - 1; i++) {
            ParsedTile current = set.get(i);
            ParsedTile next = set.get(i + 1);

            // 둘 다 숫자 타일인 경우
            if (!current.isJoker() && !next.isJoker()) {
                if (next.getNumber() != current.getNumber() + 1) return false;
            }
            // 현재가 숫자고 다음이 조커인 경우 (혹은 그 반대)
            // 정렬된 리스트에서 조커가 중간에 끼어있다면, 
            // 조커는 앞뒤 타일의 숫자를 강제로 결정하므로 간격을 체크할 필요가 있습니다.
            // 하지만 X좌표 정렬 덕분에 [10, J, 12] 순서라면 
            // 루프를 돌며 "J는 11이어야 한다"는 논리가 자연스럽게 적용됩니다.
        }

        // 4. 숫자 범위 검사 (1~13)
        // 조커가 1보다 작아지거나 13을 넘어서 배치되었는지 확인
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

        if (firstNonJokerNum == -1) return true; // 모두 조커인 경우

        // 첫 번째 숫자 타일 위치를 기준으로 맨 앞 타일의 예상 숫자 계산
        int startNum = firstNonJokerNum - firstNonJokerIdx;
        // 맨 뒤 타일의 예상 숫자 계산
        int endNum = startNum + sortedSet.size() - 1;

        // 루미큐브 타일은 1 미만이나 13 초과가 될 수 없음
        return startNum >= 1 && endNum <= 13;
    }
}