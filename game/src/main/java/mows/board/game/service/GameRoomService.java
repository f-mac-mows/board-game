package mows.board.game.service;

import java.util.List;
import java.util.concurrent.TimeUnit;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import mows.board.game.dto.CreateRoomRequest;
import mows.board.game.dto.GameMessage;
import mows.board.game.dto.GameRoomResponse;
import mows.board.game.entity.GameRoom;
import mows.board.game.repository.GameRoomRepository;
import mows.board.game.repository.UserRepository;
import mows.board.game.type.GameStatus;
import mows.board.game.type.GameType;

@Service
@RequiredArgsConstructor
public class GameRoomService {

    private final GameRoomRepository gameRoomRepository;
    private final RedisTemplate<String, Object> redisTemplate;
    private final SimpMessagingTemplate messagingTemplate;
    private final UserRepository userRepository;

    // Redis 키 접두사
    private static final String USER_ROOM_KEY = "user_at_room:";

    // 참여 여부 확인
    private void validateUserNotInAnyRoom(String nickname) {
        if (Boolean.TRUE.equals(redisTemplate.hasKey(USER_ROOM_KEY + nickname))) {
            throw new IllegalStateException("이미 참여 중인 방이 있습니다.");
        }
    }

    @Transactional
    public GameRoomResponse createRoom(CreateRoomRequest dto, String email) {
        String nickname = getNickname(email);

        validateUserNotInAnyRoom(nickname); // 중복 체크

        GameType type = dto.getGameType();

        GameRoom room = GameRoom.builder()
                        .title(dto.getTitle())
                        .hostNickname(nickname)
                        .gameType(type)
                        .maxPlayers(type.getMaxPlayers())
                        .status(GameStatus.WAITING)
                        .build();
        GameRoom savedRoom = gameRoomRepository.save(room);
        
        // Redis에 유저 상태 저장
        redisTemplate.opsForValue().set(USER_ROOM_KEY + nickname, savedRoom.getId().toString(), 24, TimeUnit.HOURS);

        return GameRoomResponse.from(savedRoom);
    }

    public List<GameRoomResponse> getAllWaitingRooms() {
        return gameRoomRepository.findAllByStatusNotOrderByStatusDescCreatedAtDesc(GameStatus.FINISHED)
                .stream()
                .map(GameRoomResponse::from)
                .toList();
    }

    @Transactional
    public void joinRoom(Long roomId, String email) {
        String nickname = getNickname(email);

        validateUserNotInAnyRoom(nickname);

        GameRoom room = gameRoomRepository.findById(roomId)
                        .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 방입니다."));

        room.join();

        redisTemplate.opsForValue().set(USER_ROOM_KEY + nickname, roomId.toString(), 24, TimeUnit.HOURS);
        
        // 알림 전송: /topic/room/{roomId}
        sendRoomMessage(roomId, nickname, GameMessage.MessageType.ENTER, nickname + "님이 입장하셨습니다.", room.getCurrentPlayers());
    }

    @Transactional
    public void leaveRoom(Long roomId, String email) {
        String nickname = getNickname(email);

        GameRoom room = gameRoomRepository.findById(roomId).orElse(null);

        // Redis에서 유저 상태 삭제
        redisTemplate.delete(USER_ROOM_KEY + nickname);

        if (room != null) {
            room.leave();

            if (room.getCurrentPlayers() <= 0) {
                gameRoomRepository.delete(room);
            } else {
                // 퇴장 알림 + 인원 감소 반영
                sendRoomMessage(roomId, nickname, GameMessage.MessageType.LEAVE, nickname + "님이 나갔습니다.", room.getCurrentPlayers());
            }
        }
    }

    @Transactional
    public void startGame(Long roomId, String email) {
        String hostNickname = getNickname(email);

        GameRoom room = gameRoomRepository.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("방을 찾을 수 없습니다."));

        // 방장 권한 체크
        if (!room.getHostNickname().equals(hostNickname)) {
            throw new IllegalStateException("방장만 게임을 시작할 수 있습니다.");
        }

        // 상태 변경
        room.start();

        // 모든 참가자에게 실시간 알림
        sendRoomMessage(roomId, "SYSTEM", GameMessage.MessageType.TALK, "게임이 곧 시작됩니다!", room.getCurrentPlayers());
    }

    public void sendChatMessage(GameMessage message) {
        messagingTemplate.convertAndSend("/topic/room/" + message.getRoomId(), message);
    }

    private void sendRoomMessage(Long roomId, String sender, GameMessage.MessageType type, String message, int currentPlayers) {
        GameMessage gameMessage = GameMessage.builder()
                .type(type)
                .roomId(roomId)
                .sender(sender)
                .message(message)
                .currentPlayers(currentPlayers)
                .build();
        messagingTemplate.convertAndSend("/topic/room/" + roomId, gameMessage);
    }

    @Transactional
    private String getNickname(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다.")).getNickname();
    }
}
