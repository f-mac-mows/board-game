package mows.board.game.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import mows.board.game.dto.AchievementDto;
import mows.board.game.entity.User;
import mows.board.game.repository.UserRepository;
import mows.board.game.service.AchievementService;
import mows.board.game.type.AchievementCode;

@RestController
@RequestMapping("/api/v1/achievements")
@RequiredArgsConstructor
public class AchievementController {

    private final AchievementService achievementService;
    private final UserRepository userRepository;

    /**
     * 유저의 모든 업적 진행 현황 조회
     */
    @GetMapping
    public ResponseEntity<List<AchievementDto.Response>> getMyAchievements(@AuthenticationPrincipal String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        List<AchievementDto.Response> responses = achievementService.getUserAchievements(user.getId());
        return ResponseEntity.ok(responses);
    }

    /**
     * 특정 업적의 보상 수령 요청
     */
    @PostMapping("/{code}/claim")
    public ResponseEntity<AchievementDto.RewardResponse> claimAchievementReward(
        @AuthenticationPrincipal String email,
        @PathVariable AchievementCode code
    ) {
        User user = userRepository.findByEmail(email).orElseThrow();
        AchievementDto.RewardResponse response = achievementService.claimReward(user.getId(), code);
        return ResponseEntity.ok(response);
    }
}
