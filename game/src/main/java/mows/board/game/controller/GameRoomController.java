package mows.board.game.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.lang.NonNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mows.board.game.dto.CreateRoomRequest;
import mows.board.game.dto.GameRoomResponse;
import mows.board.game.dto.RoomDetailResponse;
import mows.board.game.service.GameRoomService;

@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class GameRoomController {

    private final GameRoomService gameRoomService;

    // 방 생성
    @PostMapping("/create")
    public ResponseEntity<GameRoomResponse> createRoom(@Valid @RequestBody CreateRoomRequest dto,
                                            @AuthenticationPrincipal String email) {
        return ResponseEntity.ok(gameRoomService.createRoom(dto, email));              
    }

    // 모든 대기 중인 방 목록 조회
    @GetMapping
    public ResponseEntity<List<GameRoomResponse>> getRooms() {
        return ResponseEntity.ok(gameRoomService.getAllWaitingRooms());
    }

    // ID로 방 참가
    @PostMapping("/join/{roomId}")
    public ResponseEntity<String> joinRoom(@NonNull @PathVariable Long roomId,
                                        @AuthenticationPrincipal String email) {
        gameRoomService.joinRoom(roomId, email);
        return ResponseEntity.ok("방에 참가하였습니다. ID: " + roomId);
    }

    // 준비 상태 토글
    @PostMapping("/{roomId}/ready")
    public ResponseEntity<String> toggleReady(@NonNull @PathVariable Long roomId,
                                        @AuthenticationPrincipal String email) {
        gameRoomService.toggleReady(roomId, email);
        return ResponseEntity.ok("준비 상태가 변경되었습니다.");
    }

    @PostMapping("/{roomId}/start")
    public ResponseEntity<String> startGame(@NonNull @PathVariable Long roomId,
                                        @AuthenticationPrincipal String email) {
        gameRoomService.startGame(roomId, email);
        return ResponseEntity.ok("게임을 시작합니다.");
    }

    @PostMapping("/{roomId}/leave")
    public ResponseEntity<String> leaveRoom(@NonNull @PathVariable Long roomId,
                                        @AuthenticationPrincipal String email) {
        gameRoomService.leaveRoom(roomId, email);
        return ResponseEntity.ok("방 퇴장 성공");
    }

    @GetMapping("/{roomId}")
    public ResponseEntity<RoomDetailResponse> getRoomDetail(@NonNull @PathVariable Long roomId) {
        return ResponseEntity.ok(gameRoomService.getRoomDetail(roomId));
    }
}