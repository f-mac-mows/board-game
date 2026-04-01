package mows.board.game.rummikub;

import java.util.Map;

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
import mows.board.game.exception.GameException;
import mows.board.game.repository.UserRepository;
import mows.board.game.type.GameErrorCode;

@RestController
@RequestMapping("/api/game/rummikub")
@RequiredArgsConstructor
public class RummikubController {
    private final RummikubService rummikubService;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;

    /**
     * 1. 최종 조합 제출 (리팩토링: 데이터 반환)
     */
    @PostMapping("/{roomId}/submit")
    public ResponseEntity<Map<String, Object>> submit(@PathVariable Long roomId, 
                                     @RequestBody RummikubSubmitRequest request,
                                     @AuthenticationPrincipal String email) {
        // 서비스에서 이미 본인 손패(myHand)를 포함한 최신 상태를 반환함
        Map<String, Object> result = rummikubService.submitTurn(roomId, request);
        return ResponseEntity.ok(result);
    }

    /**
     * 2. 타일 드로우 (리팩토링: 데이터 반환)
     */
    @PostMapping("/{roomId}/draw")
    public ResponseEntity<Map<String, Object>> draw(@PathVariable Long roomId, 
                                   @AuthenticationPrincipal String email) {
        String nickname = getNicknameByEmail(email);
        Map<String, Object> result = rummikubService.drawTile(roomId, nickname);
        return ResponseEntity.ok(result);
    }

    /**
     * 3. 실시간 이동 로그 (좌표 전송은 Void 유지)
     */
    @PostMapping("/{roomId}/move")
    public ResponseEntity<Void> move(@PathVariable Long roomId, 
                                   @RequestBody RummikubMoveRequest request,
                                   @AuthenticationPrincipal String email) {
        String nickname = getNicknameByEmail(email);
        rummikubService.recordTileMove(roomId, nickname, request);
        return ResponseEntity.ok().build();
    }

    /**
     * 3-2. 배치 타일 이동
     */
    @PostMapping("/{roomId}/move-batch")
    public ResponseEntity<Void> moveBatch(@PathVariable Long roomId, 
                                        @RequestBody RummikubBatchMoveRequest request,
                                        @AuthenticationPrincipal String email) {
        String nickname = getNicknameByEmail(email);
        rummikubService.recordBatchMove(roomId, nickname, request);
        return ResponseEntity.ok().build();
    }

    /**
     * 4. 게임 상태 동기화 (새로고침/상대방 턴 종료 시)
     */
    @GetMapping("/{roomId}/sync")
    public ResponseEntity<Map<String, Object>> syncGame(@PathVariable Long roomId, 
                                                    @AuthenticationPrincipal String email) {
        Map<String, Object> response = rummikubService.getGameSyncData(roomId);
        String nickname = getNicknameByEmail(email);
        
        // 본인의 손패 정보를 추가해서 내려줌
        response.put("myHand", rummikubService.getPlayerHand(roomId, nickname));
        return ResponseEntity.ok(response);
    }

    // 유틸리티 메서드
    private String getNicknameByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new GameException(GameErrorCode.USER_NOT_FOUND))
                .getNickname();
    }

    /**
     * 5. 에러 핸들러
     */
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
