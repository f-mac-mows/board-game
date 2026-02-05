package mows.board.game.type;

public enum LogAction {
    ROLL, RECORD, KEEP, TIMEOUT_AUTO_RECORD, GAME_END,

    // 루미큐브 전용
    TILE_DRAW,      // 타일 더미에서 한 장 뽑기
    TILE_MOVE,      // 기존 타일의 위치 변경 (Board <-> Board, Hand -> Board)
    SET_PLACED,     // 유효한 세트 한 덩어리를 바닥에 내려놓음
    TURN_SUBMIT,    // 최종 턴 제출 (검증 완료 상태)
    INITIAL_MELD    // 첫 등록 (30점 이상) 성공
}
