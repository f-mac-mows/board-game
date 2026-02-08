package mows.board.game.rummikub;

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
import mows.board.game.dto.ErrorResponse;
import mows.board.game.entity.User;
import mows.board.game.exception.GameException;
import mows.board.game.repository.UserRepository;
import mows.board.game.rummikub.entity.RummikubPlayer;
import mows.board.game.rummikub.repository.RummikubPlayerRepository;
import mows.board.game.type.GameErrorCode;

@RestController
@RequestMapping("/api/game/rummikub")
@RequiredArgsConstructor
public class RummikubController {
    private final RummikubService rummikubService;
    private final UserRepository userRepository;
    private final RedisTemplate<String, Object> redisTemplate;
    private final RummikubPlayerRepository playerRepository;
    private final SimpMessagingTemplate messagingTemplate;

    private static final String TIMER_KEY = "rummikub:timer:";

    /**
     * 1. 최종 조합 제출
     */
    @PostMapping("/{roomId}/submit")
    public ResponseEntity<Void> submit(@PathVariable Long roomId, 
                                     @RequestBody RummikubSubmitRequest request,
                                     @AuthenticationPrincipal String email) {
        rummikubService.submitTurn(roomId, request);
        return ResponseEntity.ok().build();
    }

    /**
     * 2. 타일 드로우 (턴 넘기기)
     */
    @PostMapping("/{roomId}/draw")
    public ResponseEntity<Void> draw(@PathVariable Long roomId, 
                                   @AuthenticationPrincipal String email) {
        String nickname = userRepository.findByEmail(email).orElseThrow().getNickname();
        rummikubService.drawTile(roomId, nickname);
        return ResponseEntity.ok().build();
    }

    /**
     * 3. 실시간 이동 로그 (동기화 및 저장)
     */
    @PostMapping("/{roomId}/move")
    public ResponseEntity<Void> move(@PathVariable Long roomId, 
                                   @RequestBody RummikubMoveRequest request,
                                   @AuthenticationPrincipal String email) {
        String nickname = userRepository.findByEmail(email).orElseThrow().getNickname();
        rummikubService.recordTileMove(roomId, nickname, request);
        return ResponseEntity.ok().build();
    }

    /**
     * 3-2. 배치 타일 이동 (그룹 드래그 대응)
     */
    @PostMapping("/{roomId}/move-batch")
    public ResponseEntity<Void> moveBatch(@PathVariable Long roomId, 
                                        @RequestBody RummikubBatchMoveRequest request,
                                        @AuthenticationPrincipal String email) {
        String nickname = userRepository.findByEmail(email).orElseThrow().getNickname();
        rummikubService.recordBatchMove(roomId, nickname, request);
        return ResponseEntity.ok().build();
    }

    /**
     * 4. 게임 상태 동기화 (새로고침 대응)
     */
    @GetMapping("/{roomId}/sync")
    public ResponseEntity<Map<String, Object>> syncGame(@PathVariable Long roomId, 
                                                    @AuthenticationPrincipal String email) {
        // 1. 공통 데이터 (바닥, 턴 정보 등)
        Map<String, Object> response = rummikubService.getGameSyncData(roomId);
        
        // 2. 요청한 유저의 개인 데이터 (내 손패)
        User user = userRepository.findByEmail(email).orElseThrow();
        RummikubPlayer player = playerRepository.findByGameIdAndNickname(roomId, user.getNickname())
                .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND));
                                                      
        response.put("myHand", rummikubService.deserializeTiles(player.getHandTiles()));

        // 3. 타이머 정보 (Redis)
        Long remainingTime = redisTemplate.getExpire(TIMER_KEY + roomId, TimeUnit.SECONDS);
        response.put("remainingSeconds", (remainingTime != null && remainingTime > 0) ? remainingTime : 0);

        return ResponseEntity.ok(response);
    }

    /**
     * 5. 에러 핸들러
     */
    @MessageExceptionHandler
    public void handleMessageException(Exception e, StompHeaderAccessor accessor) {
      String nickname = (String) accessor.getSessionAttributes().get("nickname");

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
      if (nickname != null) {
        messagingTemplate.convertAndSendToUser(nickname, "/queue/errors", errorResponse);
      }
    }
}
