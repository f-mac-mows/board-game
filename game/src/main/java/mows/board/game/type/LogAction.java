package mows.board.game.type;

public enum LogAction {
    // 공용
    GAME_END,

    // 야추 전용
    ROLL, RECORD, KEEP, TIMEOUT_AUTO_RECORD,

    // 루미큐브 전용
    DRAW_TILE,      // 타일 더미에서 한 장 뽑기
    TILE_MOVE,      // 기존 타일의 위치 변경 (Board <-> Board, Hand -> Board)
    TURN_SUBMIT,    // 최종 턴 제출 (검증 완료 상태)
    INITIAL_MELD,    // 첫 등록 (30점 이상) 성공
    TIMEOUT
}
