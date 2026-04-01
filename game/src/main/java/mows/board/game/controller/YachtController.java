package mows.board.game.controller;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.NonNull;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import mows.board.game.dto.DiceStatusResponse;
import mows.board.game.dto.ErrorResponse;
import mows.board.game.dto.KeepIndicesRequest;
import mows.board.game.dto.RollDiceRequest;
import mows.board.game.dto.ScoreRecordRequest;
import mows.board.game.dto.YachtResultResponse;
import mows.board.game.entity.YachtGame;
import mows.board.game.exception.GameException;
import mows.board.game.repository.UserRepository;
import mows.board.game.repository.YachtGameRepository;
import mows.board.game.service.YachtService;

@RestController
@RequestMapping("/api/game/yacht")
@RequiredArgsConstructor
public class YachtController {
    private final YachtService yachtService;
    private final YachtGameRepository yachtGameRepository;
    private final RedisTemplate<String, Object> redisTemplate;
    private final SimpMessagingTemplate messagingTemplate;
    private final UserRepository userRepository;

    @PostMapping("/{gameId}/roll")
    public ResponseEntity<DiceStatusResponse> rollDice(
            @NonNull @PathVariable Long gameId,
            @RequestBody RollDiceRequest request,
            @AuthenticationPrincipal String email
    ) {
      String nickname = userRepository.findByEmail(email).orElseThrow().getNickname();
      yachtService.rollDice(gameId, nickname, request.getKeepIndices());
      return ResponseEntity.ok().build();
    }

    @PostMapping("/{gameId}/record")
    public ResponseEntity<Void> recordScore(
            @NonNull @PathVariable Long gameId,
            @RequestBody ScoreRecordRequest request,
            @AuthenticationPrincipal String email
    ) {
      String nickname = userRepository.findByEmail(email).orElseThrow().getNickname();
      yachtService.recordScore(gameId, nickname, request.getCategory());
      return ResponseEntity.ok().build();
    }

    @PostMapping("/{gameId}/keep")
    public ResponseEntity<Void> keep(@NonNull @PathVariable Long gameId,
          @RequestBody KeepIndicesRequest request,
          @AuthenticationPrincipal String email
    ) {

      String nickname = userRepository.findByEmail(email).orElseThrow().getNickname();
      yachtService.updateKeepStatus(gameId, nickname, request.getKeepIndices());
      return ResponseEntity.ok().build();
    }

    @GetMapping("/{gameId}/sync")
    public ResponseEntity<Map<String, Object>> syncGame(@NonNull @PathVariable Long gameId) {
        String statusKey = "yacht:status:" + gameId;
        String timerKey = "yacht:timer:" + gameId;
        
        // 1. Redis 상태 조회
        Map<Object, Object> redisStatus = redisTemplate.opsForHash().entries(statusKey);
        Long remainingTime = redisTemplate.getExpire(timerKey, TimeUnit.SECONDS);
        long finalTimer = (remainingTime != null && remainingTime > 0) ? remainingTime : 45;

        // 2. Redis에 데이터가 없으면 DB에서 기본 정보 생성
        if (redisStatus.isEmpty() || !redisStatus.containsKey("lastDice")) {
            YachtGame game = yachtGameRepository.findById(gameId)
                .orElseThrow(() -> new IllegalArgumentException("게임을 찾을 수 없습니다."));

            redisStatus.put("lastDice", game.getDiceValues());
            redisStatus.put("remaining", String.valueOf(game.getRemainingRolls()));
            redisStatus.put("turn", game.getTurnNickname());
            
            // Redis 저장 시 모두 String으로 변환 (ClassCastException 방지)
            Map<String, String> safeStatus = new HashMap<>();
            redisStatus.forEach((k, v) -> safeStatus.put(String.valueOf(k), String.valueOf(v)));
            redisTemplate.opsForHash().putAll(statusKey, safeStatus);
            redisTemplate.expire(statusKey, 45, TimeUnit.MINUTES);
        }
        
        // 강제로 타이머 값 추가
        redisStatus.put("timerSeconds", String.valueOf(finalTimer));

        // 3. 현재 점수판 데이터 가져오기
        YachtResultResponse scoreData = yachtService.getFinalResult(gameId);

        // 4. 전체 응답 조립
        Map<String, Object> response = new HashMap<>();
        response.put("status", redisStatus); // 주사위, 남은 횟수, 턴, 타이머
        response.put("scoreCards", scoreData.getScoreCards()); // 점수판 리스트

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{gameId}/result")
    public ResponseEntity<YachtResultResponse> getGameResult(@PathVariable Long gameId) {
      return ResponseEntity.ok(yachtService.getFinalResult(gameId));
    }

    @MessageExceptionHandler
    public void handleMessageException(Exception e, StompHeaderAccessor accessor) {
      Map<String, Object> sessionAttributes = accessor.getSessionAttributes();

        if (sessionAttributes != null) {
          String nickname = (String) sessionAttributes.get("nickname");

          // 에러 응답 객체 생성
        ErrorResponse errorResponse;
        if (e instanceof GameException ge) {
          errorResponse = ErrorResponse.of(ge.getErrorCode(), ge.getMessage());
        } else {
          errorResponse = ErrorResponse.builder()
                  .code("INTERNAL_SERVER_ERROR")
                  .message("서버 내부 오류가 발생했습니다.")
                  .build();
        }

        // 방 전체가 아닌, 에러를 유발한 "해당 유저"에게만 에러 메시지 전송
        // 클라이언트는 /user/topic/errors 를 구독하고 있어야 함
        if (nickname != null && errorResponse != null) {
          messagingTemplate.convertAndSendToUser(nickname, "/queue/errors", errorResponse);
        }
      }
    }
}
