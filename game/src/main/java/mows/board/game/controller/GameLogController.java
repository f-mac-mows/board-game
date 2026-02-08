package mows.board.game.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import mows.board.game.dto.GameLogResponse;
import mows.board.game.rummikub.RummikubGameLogResponse;
import mows.board.game.service.GameLogService;
import mows.board.game.type.GameType;

@RestController
@RequestMapping("/api/v1/logs")
@RequiredArgsConstructor
public class GameLogController {

    private final GameLogService gameLogService;

    @GetMapping("/{gameType}/{gameId}")
    public ResponseEntity<List<GameLogResponse>> getGameLogs(@PathVariable GameType gameType,
                @PathVariable Long gameId,
                @RequestParam(required = false) String lastId)
    {
        return ResponseEntity.ok(gameLogService.getGameLogs(gameType, gameId, lastId));
    }

    @GetMapping("/rummikub/{gameId}/replay")
    public ResponseEntity<List<RummikubGameLogResponse>> getRummikubReplay(@PathVariable Long gameId) {
        // GameLogService에 미리 만들어둔 상세 조회 메서드 호출
        return ResponseEntity.ok(gameLogService.getRummikubReplayLogs(gameId));
    }
}
