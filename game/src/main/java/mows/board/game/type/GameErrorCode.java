package mows.board.game.type;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum GameErrorCode {
    // 공통 에러 (1000번대)
    INVALID_ARGUMENT("COMMON_1001", "유효하지 않은 인자값입니다."),
    INVALID_STATE("COMMON_1002", "부적절한 게임 상태입니다."),
    DATA_NOT_FOUND("COMMON_1003", "데이터를 찾을 수 없습니다."),
    USER_NOT_FOUND("ERR_001", "유저를 찾을 수 없습니다."),
    SESSION_NOT_FOUND("ERR_002", "세션을 찾을 수 없습니다."),
    BLACKLISTED_EMAIL("ERR_003", "사용할 수 없는 이메일입니다."),
    UNAUTHORIZED("ERR_004", "권한이 없습니다."),

    // 요트다이스 전용 (2000번대)
    NOT_YOUR_TURN("YACHT_2001", "현재 당신의 차례가 아닙니다."),
    NO_MORE_ROLLS("YACHT_2002", "주사위를 더 이상 굴릴 수 없습니다."),
    ALREADY_FILLED("YACHT_2003", "이미 점수가 기입된 항목입니다."),
    INVALID_CATEGORY("YACHT_2004", "유효하지 않은 카테고리입니다."),

    // 루미큐브 전용 (3000번대)
    INSUFFICIENT_SCORE("RUMMIKUB_3001", "첫 등록은 30점 이상이어야 합니다."),
    NO_MORE_TILES("RUMMIKUB_3002", "더 이상 타일이 없습니다."),
    INVALID_COMBINATION("RUMMIKUB_3003", "유효하지 않은 조합입니다."),
    BAD_REQUEST("RUMMIKUB_3004", "타일 데이터 부정 조작이 감지되었습니다.");

    private final String code;
    private final String defaultMessage;
}