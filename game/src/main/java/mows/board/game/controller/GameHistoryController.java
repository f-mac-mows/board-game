package mows.board.game.controller;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.http.ResponseEntity;
import org.springframework.lang.NonNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import mows.board.game.dto.GameHistoryResponse;
import mows.board.game.entity.GameHistory;
import mows.board.game.entity.User;
import mows.board.game.exception.GameException;
import mows.board.game.repository.UserRepository;
import mows.board.game.service.GameHistoryService;
import mows.board.game.type.GameErrorCode;

@RestController
@RequestMapping("/api/v1/histories")
@RequiredArgsConstructor
public class GameHistoryController {

    private final GameHistoryService gameHistoryService;
    private final UserRepository userRepository;

    /**
     * 내 최근 전적 10건 조회
     * GET /api/v1/histories/me
     */
    @GetMapping("/me")
    public ResponseEntity<List<GameHistoryResponse>> getMyHistories(@AuthenticationPrincipal String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));
        
        Long userId = user.getId();
        List<GameHistory> histories = gameHistoryService.getRecentHistories(userId);

        List<GameHistoryResponse> responses = histories.stream()
                .map(h -> convertToResponse(h, userId))
                .collect(Collectors.toList());

        return ResponseEntity.ok(responses);
    }

    /**
     * 보상 2배 수령 API
     * POST /api/v1/histories/{historyId}/reward
     */
    @PostMapping("/{historyId}/reward")
    public ResponseEntity<Void> claimReward(
            @NonNull @PathVariable String historyId, 
            @AuthenticationPrincipal String email) {
        
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND));
        
        gameHistoryService.processDoubleReward(historyId, Objects.requireNonNull(user.getId()));
        
        return ResponseEntity.ok().build();
    }

    private GameHistoryResponse convertToResponse(GameHistory history, Long userId) {
        String result = "DRAW";
        if (history.getWinnerId() != null) {
            result = history.getWinnerId().equals(userId) ? "WIN" : "LOSE";
        }

        return GameHistoryResponse.builder()
                .id(history.getId())
                .gameId(history.getGameId())
                .gameType(history.getGameType())
                .result(result)
                .detail(history.getGameDetail())
                .createdAt(history.getCreatedAt())
                .isRewarded(history.isRewarded())
                .build();
    }
}
