package mows.board.game.controller;

import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import lombok.RequiredArgsConstructor;
import mows.board.game.dto.RankingResponse;
import mows.board.game.service.RankingService;

@RestController
@RequestMapping("/api/ranking")
@RequiredArgsConstructor
public class RankingController {

    private final RankingService rankingService;
    private final int DEFAULT_SIZE = 20; // 페이지당 출력 개수 고정

    @GetMapping("/{category}/{criteria}")
    public ResponseEntity<List<RankingResponse>> getRanking(
        @PathVariable String category, // "user" 또는 "YACHT"
        @PathVariable String criteria, // "level", "played", "mmr"
        @RequestParam(defaultValue = "0") int page
    ) {
        String key;
        if ("user".equalsIgnoreCase(category)) {
            // 통합 랭킹: ranking:user:level, ranking:user:played
            key = "ranking:user:" + criteria.toLowerCase();
        } else {
            // 게임 랭킹: ranking:game:YACHT:mmr, ranking:game:YACHT:level
            key = "ranking:game:" + category.toUpperCase() + ":" + criteria.toLowerCase();
        }
        return ResponseEntity.ok(rankingService.getRanking(key, page, DEFAULT_SIZE));
    }
}