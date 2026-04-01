package mows.board.game.controller;

import lombok.RequiredArgsConstructor;
import mows.board.game.dto.QuestDto;
import mows.board.game.entity.User;
import mows.board.game.repository.UserRepository;
import mows.board.game.service.QuestService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/v1/quests")
@RequiredArgsConstructor
public class QuestController {

    private final QuestService questService;
    private final UserRepository userRepository;

    /**
     * 오늘의 퀘스트 목록 조회
     * GET /api/v1/quests
     */
    @GetMapping
    public ResponseEntity<List<QuestDto.Response>> getMyQuests(@AuthenticationPrincipal String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));
        
        List<QuestDto.Response> responses = questService.getDailyQuests(Objects.requireNonNull(user.getId()));
        return ResponseEntity.ok(responses);
    }

    /**
     * 퀘스트 보상 수령
     * POST /api/v1/quests/{questId}/claim
     */
    @PostMapping("/{questId}/claim")
    public ResponseEntity<QuestDto.RewardInfo> claimReward(
            @AuthenticationPrincipal String email,
            @PathVariable Long questId) {
        
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));

        QuestDto.RewardInfo rewardInfo = questService.claimReward(user.getId(), questId);
        return ResponseEntity.ok(rewardInfo);
    }
}