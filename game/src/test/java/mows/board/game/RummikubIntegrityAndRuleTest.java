package mows.board.game;

import mows.board.game.rummikub.RummikubValidator;
import mows.board.game.rummikub.entity.RummikubBoardTile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class RummikubIntegrityAndRuleTest {

    private RummikubValidator validator;

    @BeforeEach
    void setUp() {
        validator = new RummikubValidator();
    }

    @Test
    @DisplayName("실제 유저 데이터 기반: Group(12)과 Run(5-6-7) 유효성 검증")
    void testActualDataValidation() {
        // Given
        List<RummikubBoardTile> boardTiles = new ArrayList<>();
        long setId1 = 1770707548330L;
        long setId2 = 1770707562800L;

        // Group 12 (Black, Blue, Red)
        boardTiles.add(createTile(103, "BLACK_12", 511.5, 276.8, setId1));
        boardTiles.add(createTile(77, "BLUE_12", 566.5, 276.8, setId1));
        boardTiles.add(createTile(12, "RED_12", 456.5, 276.8, setId1)); // X좌표가 가장 작음 (정렬 테스트)

        // Run 5-6-7 (Blue)
        boardTiles.add(createTile(70, "BLUE_5", 220.0, 335.3, setId2));
        boardTiles.add(createTile(19, "BLUE_6", 275.0, 335.3, setId2));
        boardTiles.add(createTile(72, "BLUE_7", 330.0, 335.3, setId2));

        // When & Then
        assertTrue(validator.validateTable(boardTiles), "서로 다른 setId를 가진 뭉치들이 모두 유효해야 합니다.");
    }

    @Test
    @DisplayName("조커가 포함된 Run의 점수 계산 검증 (BLUE 10 - JOKER - BLUE 12)")
    void testJokerRunScore() {
        // Given
        long setId = 100L;
        List<RummikubBoardTile> set = List.of(
            createTile(10, "BLUE_10", 100, 100, setId),
            createTile(999, "JOKER", 150, 100, setId),
            createTile(12, "BLUE_12", 200, 100, setId)
        );

        // When
        // validateInitialMeld 내부에서 calculateSetScore 호출됨
        boolean isMeldValid = validator.validateInitialMeld(set, Collections.emptySet());

        // Then
        // 10 + 11(Joker) + 12 = 33점이어야 함 -> 30점 룰 통과
        assertTrue(isMeldValid, "조커가 11로 계산되어 33점이 되어야 합니다.");
    }

    @Test
    @DisplayName("30점 룰: 기존 바닥 타일을 제외한 새 타일 포함 세트만 계산")
    void testInitialMeldWithExistingTiles() {
        // Given
        Set<Integer> existingIds = Set.of(1, 2, 3); // 이미 바닥에 있던 타일들 (예: 6-7-8)
        
        List<RummikubBoardTile> currentBoard = new ArrayList<>();
        // 세트 1: 기존 타일로만 구성됨 (6-7-8) -> 30점 계산에서 제외되어야 함
        currentBoard.add(createTile(1, "RED_6", 10, 10, 10L));
        currentBoard.add(createTile(2, "RED_7", 20, 10, 10L));
        currentBoard.add(createTile(3, "RED_8", 30, 10, 10L));

        // 세트 2: 새로 낸 타일 (10-10-10) -> 30점
        currentBoard.add(createTile(100, "RED_10", 100, 100, 20L));
        currentBoard.add(createTile(101, "BLACK_10", 110, 100, 20L));
        currentBoard.add(createTile(102, "BLUE_10", 120, 100, 20L));

        // When
        boolean result = validator.validateInitialMeld(currentBoard, existingIds);

        // Then
        assertTrue(result, "새로 낸 타일이 포함된 세트만으로 30점이 되어야 성공입니다.");
    }

    @Test
    @DisplayName("Run 범위 검사: 조커가 1 미만이나 13 초과가 되는 배치 차단")
    void testInvalidRunRangeWithJoker() {
        // Given: JOKER - RED_1 - RED_2 (조커가 0이 되어야 하므로 무효)
        List<RummikubBoardTile> invalidSet = List.of(
            createTile(999, "JOKER", 10, 100, 1L),
            createTile(1, "RED_1", 20, 100, 1L),
            createTile(2, "RED_2", 30, 100, 1L)
        );

        // When & Then
        assertFalse(validator.validateTable(invalidSet), "조커가 1 미만(0)의 위치에 올 수 없습니다.");
    }

    private RummikubBoardTile createTile(int id, String value, double x, double y, long setId) {
        return RummikubBoardTile.builder()
                .tileId(id)
                .tileValue(value)
                .x(x)
                .y(y)
                .setId(setId)
                .build();
    }

    @Test
    @DisplayName("부정 등록 테스트: 남의 타일(10,11)에 내 타일(12)을 붙여 30점 넘기기 시도")
    void testInvalidInitialMeldBorrowing() {
        Set<Integer> existingIds = Set.of(1, 2); // 바닥 타일 ID
        List<RummikubBoardTile> tiles = List.of(
            createTile(1, "RED_10", 10, 10, 1L), // 기존
            createTile(2, "RED_11", 20, 10, 1L), // 기존
            createTile(100, "RED_12", 30, 10, 1L) // 신규
        );
        assertFalse(validator.validateInitialMeld(tiles, existingIds), "남의 타일을 빌려 30점을 채우면 안 됩니다.");
    }

    @Test
    @DisplayName("조커 중복 테스트: 8-J-J-11")
    void testDoubleJokerRun() {
        List<RummikubBoardTile> run = List.of(
            createTile(8, "BLUE_8", 10, 10, 1L),
            createTile(999, "JOKER", 20, 10, 1L),
            createTile(888, "JOKER", 30, 10, 1L),
            createTile(11, "BLUE_11", 40, 10, 1L)
        );
        assertTrue(validator.validateTable(run), "조커 2개가 연속되어도 유효한 연속이어야 합니다.");
    }
}