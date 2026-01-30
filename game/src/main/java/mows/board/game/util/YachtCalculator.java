package mows.board.game.util;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class YachtCalculator {
    // 주사위 5개의 합 (Choice)
    public static int calculateSum(int[] dice) {
        return Arrays.stream(dice).sum();
    }

    // 특정 숫자의 합 (Ones~ Sixes)
    public static int calculateSubTotal(int[] dice, int target) {
        return (int) Arrays.stream(dice).filter(d -> d == target).count() * target;
    }

    // 4 of a Kind
    public static int calculateFourOfAKind(int[] dice) {
        Map<Integer, Long> counts = getCounts(dice);
        return counts.values().stream().anyMatch(c -> c >= 4) ? calculateSum(dice) : 0;
    }

    // Full House (3개 동일 + 2개 동일)
    public static int calculateFullHouse(int[] dice) {
        Map<Integer, Long> counts = getCounts(dice);
        
        // 3개인 눈과 2개인 눈이 각각 존재하는지 확인
        boolean hasThree = counts.containsValue(3L);
        boolean hasTwo = counts.containsValue(2L);
        boolean isFive = counts.containsValue(5L); // 야추를 풀하우스로 인정할 경우

        if ((hasThree && hasTwo) || isFive) {
            return 25;
        }
        return 0;
    }

    // Small Straight
    public static int calculateSmallStraight(int[] dice) {
        List<Integer> distinctSorted = getDistinctSorted(dice);
        String sequence = distinctSorted.stream().map(String::valueOf).collect(Collectors.joining());

        if (sequence.contains("1234") || sequence.contains("2345") || sequence.contains("3456")) {
            return 15;
        }
        return 0;
    }

    // Large Straight
    public static int calculateLargeStraight(int[] dice) {
        List<Integer> distinctSorted = getDistinctSorted(dice);
        if (distinctSorted.size() < 5) {
            return 0;
        }

        String sequence = distinctSorted.stream().map(String::valueOf).collect(Collectors.joining());
        if (sequence.equals("12345") || sequence.equals("23456")) {
            return 30;
        }
        return 0;
    }

    // Yacht
    public static int calculateYacht(int[] dice) {
        Map<Integer, Long> counts = getCounts(dice);
        return counts.size() == 1 ? 50 : 0;
    }

    // --- Helper ---
    private static Map<Integer, Long> getCounts(int[] dice) {
        return Arrays.stream(dice).boxed()
                .collect(Collectors.groupingBy(d -> d, Collectors.counting()));
    }

    private static List<Integer> getDistinctSorted(int[] dice) {
        return Arrays.stream(dice).distinct().sorted().boxed().toList();
    }
}
