package mows.board.game.controller;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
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
            @PathVariable Long gameId,
            @RequestBody RollDiceRequest request,
            @AuthenticationPrincipal String email
    ) {
      String nickname = userRepository.findByEmail(email).orElseThrow().getNickname();
      yachtService.rollDice(gameId, nickname, request.getKeepIndices());
      return ResponseEntity.ok().build();
    }

    @PostMapping("/{gameId}/record")
    public ResponseEntity<Void> recordScore(
            @PathVariable Long gameId,
            @RequestBody ScoreRecordRequest request,
            @AuthenticationPrincipal String email
    ) {
      String nickname = userRepository.findByEmail(email).orElseThrow().getNickname();
      yachtService.recordScore(gameId, nickname, request.getCategory());
      return ResponseEntity.ok().build();
    }

    @PostMapping("/{gameId}/keep")
    public ResponseEntity<Void> keep(@PathVariable Long gameId,
          @RequestBody KeepIndicesRequest request,
          @AuthenticationPrincipal String email
    ) {

      String nickname = userRepository.findByEmail(email).orElseThrow().getNickname();
      yachtService.updateKeepStatus(gameId, nickname, request.getKeepIndices());
      return ResponseEntity.ok().build();
    }

    @GetMapping("/{gameId}/sync")
    public ResponseEntity<Map<Object, Object>> syncGame(@PathVariable Long gameId) {
      // Redis에서 조회
      String redisKey = "yacht:status:" + gameId;
      Map<Object, Object> status = redisTemplate.opsForHash().entries(redisKey);

      // 없다면 DB에서 가져오기
      if (status.isEmpty()) {
        YachtGame game = yachtGameRepository.findById(gameId)
            .orElseThrow(() -> new IllegalArgumentException("게임을 찾을 수 없습니다."));

        status.put("lastDice", game.getDiceValues());
        status.put("remaining", String.valueOf(game.getRemainingRolls()));
        status.put("turn", game.getTurnNickname());

        // Redis에 다시 캐싱
        redisTemplate.opsForHash().putAll(redisKey, status);
        redisTemplate.expire(redisKey, 30, TimeUnit.MINUTES);
      }

      return ResponseEntity.ok(status);
    }

    @GetMapping("/{gameId}/result")
    public ResponseEntity<YachtResultResponse> getGameResult(@PathVariable Long gameId) {
      return ResponseEntity.ok(yachtService.getFinalResult(gameId));
    }

    @MessageExceptionHandler
    public void handleMessageException(Exception e, StompHeaderAccessor accessor) {
      String nickname = (String) accessor.getSessionAttributes().get("nickname");

      // 에러 응답 객체 생성
      ErrorResponse errorResponse;
      if (e instanceof GameException ge) {
        errorResponse = ErrorResponse.builder()
                .code(ge.getErrorCode())
                .message(ge.getMessage())
                .build();
      } else {
        errorResponse = ErrorResponse.builder()
                .code("INTERNAL_SERVER_ERROR")
                .message("서버 내부 오류가 발생했습니다.")
                .build();
      }

      // 방 전체가 아닌, 에러를 유발한 "해당 유저"에게만 에러 메시지 전송
      // 클라이언트는 /user/topic/errors 를 구독하고 있어야 함
      if (nickname != null) {
        messagingTemplate.convertAndSendToUser(nickname, "/queue/errors", errorResponse);
      }
    }
}
