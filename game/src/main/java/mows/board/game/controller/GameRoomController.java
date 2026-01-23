package mows.board.game.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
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
import mows.board.game.entity.GameRoom;
import mows.board.game.entity.User;
import mows.board.game.repository.UserRepository;
import mows.board.game.service.GameRoomService;

@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class GameRoomController {

    private final GameRoomService gameRoomService;
    private final UserRepository userRepository;

    // 방 생성
    @PostMapping("/create")
    public ResponseEntity<GameRoom> createRoom(@Valid @RequestBody CreateRoomRequest dto,
                                            @AuthenticationPrincipal String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        return ResponseEntity.ok(gameRoomService.createRoom(dto, user.getNickname()));              
    }

    // 모든 대기 중인 방 목록 조회
    @GetMapping
    public ResponseEntity<List<GameRoom>> getRooms() {
        return ResponseEntity.ok(gameRoomService.getAllWaitingRooms());
    }

    // ID로 방 참가
    @PostMapping("/join/{roomId}")
    public ResponseEntity<String> joinRoom(@PathVariable Long roomId,
                                        @AuthenticationPrincipal String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        gameRoomService.joinRoom(roomId, user.getNickname());
        return ResponseEntity.ok("방에 참가하였습니다. ID: " + roomId);
    }

    @PostMapping("/{roomId}/leave")
    public ResponseEntity<String> leaveRoom(@PathVariable Long roomId,
                                        @AuthenticationPrincipal String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        gameRoomService.leaveRoom(roomId, user.getNickname());
        return ResponseEntity.ok("방 퇴장 성공");
    }
}