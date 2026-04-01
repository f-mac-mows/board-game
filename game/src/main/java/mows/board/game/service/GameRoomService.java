package mows.board.game.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.lang.NonNull;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.annotation.Transactional;

import mows.board.game.dto.CreateRoomRequest;
import mows.board.game.dto.GameMessage;
import mows.board.game.dto.GameRoomResponse;
import mows.board.game.dto.PlayerInfoResponse;
import mows.board.game.dto.RoomDetailResponse;
import mows.board.game.entity.GameRoom;
import mows.board.game.entity.User;
import mows.board.game.entity.UserStat;
import mows.board.game.exception.GameException;
import mows.board.game.repository.GameRoomRepository;
import mows.board.game.repository.UserRepository;
import mows.board.game.repository.UserStatRepository;
import mows.board.game.type.GameErrorCode;
import mows.board.game.type.GameStatus;
import mows.board.game.type.GameType;

@Service
public class GameRoomService {

    private final Map<GameType, GameEngine> gameEngines;
    
    private final GameRoomRepository gameRoomRepository;
    private final RedisTemplate<String, Object> redisTemplate;
    private final SimpMessagingTemplate messagingTemplate;
    private final UserRepository userRepository;
    private final UserStatRepository userStatRepository;

    // Redis 키 접두사
    private static final String USER_ROOM_KEY = "user_at_room:";
    private static final String ROOM_MEMBERS_KEY = "room:%d:members";
    private static final String ROOM_READY_KEY = "room:%d:ready";

    public GameRoomService(List<GameEngine> engines, 
                           GameRoomRepository gameRoomRepository,
                           RedisTemplate<String, Object> redisTemplate,
                           SimpMessagingTemplate messagingTemplate,
                           UserRepository userRepository,
                           UserStatRepository userStatRepository) {
        this.gameEngines = engines.stream()
                .collect(Collectors.toMap(GameEngine::getSupportedGameType, engine -> engine));
        this.gameRoomRepository = gameRoomRepository;
        this.redisTemplate = redisTemplate;
        this.messagingTemplate = messagingTemplate;
        this.userRepository = userRepository;
        this.userStatRepository = userStatRepository;
    }

    // 참여 여부 확인
    private void validateUserNotInAnyRoom(String nickname) {
        Object roomIdObj = redisTemplate.opsForValue().get(USER_ROOM_KEY + nickname);
    
        if (roomIdObj != null) {
            Long roomId = Long.parseLong(roomIdObj.toString());
            
            // 1. 실제로 DB에 방이 존재하는지 확인
            boolean roomExists = gameRoomRepository.existsById(roomId);
            
            // 2. Redis 멤버 리스트에 내가 실제로 들어있는지 확인
            Boolean isMember = redisTemplate.opsForSet().isMember(Objects.requireNonNull(String.format(ROOM_MEMBERS_KEY, roomId)), Objects.requireNonNull(nickname));

            if (!roomExists || !Boolean.TRUE.equals(isMember)) {
                // 정보가 꼬인 상태이므로 잘못된 Redis 키 삭제 후 진행 허용
                redisTemplate.delete(USER_ROOM_KEY + nickname);
                return;
            }

            // 진짜로 참여 중인 경우에만 예외 발생
            throw new IllegalStateException("이미 참여 중인 방이 있습니다. (방 번호: " + roomId + ")");
        }
    }

    @Transactional
    public GameRoomResponse createRoom(CreateRoomRequest dto, String email) {
        String nickname = Optional.ofNullable(getNickname(email))
            .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND, "닉네임을 찾을 수 없습니다."));

        validateUserNotInAnyRoom(nickname); // 중복 체크

        GameType type = dto.getGameType();

        GameRoom room = GameRoom.builder()
                        .title(dto.getTitle())
                        .hostNickname(nickname)
                        .gameType(type)
                        .maxPlayers(type.getMaxPlayers())
                        .status(GameStatus.WAITING)
                        .build();
        GameRoom savedRoom = gameRoomRepository.save(Objects.requireNonNull(room));
        
        // Redis에 유저 상태 저장
        String roomKey = String.format(ROOM_MEMBERS_KEY, savedRoom.getId());
        String readyKey = String.format(ROOM_READY_KEY, savedRoom.getId());

        redisTemplate.opsForValue().set(USER_ROOM_KEY + nickname, Objects.requireNonNull(savedRoom.getId().toString()), 24, TimeUnit.HOURS);
        redisTemplate.opsForSet().add(Objects.requireNonNull(roomKey), nickname);
        redisTemplate.opsForHash().put(Objects.requireNonNull(readyKey), Objects.requireNonNull(nickname), "false"); // 방장은 자동 준비(또는 고정)
        
        broadcastRoomList();

        return GameRoomResponse.from(savedRoom);
    }

    public List<GameRoomResponse> getAllWaitingRooms() {
        return gameRoomRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(GameRoomResponse::from)
                .toList();
    }

    @Transactional
    public void joinRoom(@NonNull Long roomId, String email) {
        String nickname = getNickname(email);

        validateUserNotInAnyRoom(nickname);

        GameRoom room = gameRoomRepository.findById(roomId)
                        .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 방입니다."));

        room.join();

        redisTemplate.opsForValue().set(USER_ROOM_KEY + nickname, Objects.requireNonNull(roomId.toString()), 24, TimeUnit.HOURS);
        redisTemplate.opsForSet().add(Objects.requireNonNull(String.format(ROOM_MEMBERS_KEY, roomId)), nickname);
        redisTemplate.opsForHash().put(Objects.requireNonNull(String.format(ROOM_READY_KEY, roomId)), Objects.requireNonNull(nickname), "false"); // 신규 유저는 비준비 상태

        // 알림 전송: /topic/room/{roomId}
        broadcastRoomDetail(roomId);
        broadcastRoomList();
    }

    @Transactional
    public void toggleReady(@NonNull Long roomId, String email) {
        String nickname = getNickname(email);
        String readyKey = String.format(ROOM_READY_KEY, roomId);

        // 현재 상태 확인 후 반전
        String readyStr = (String) redisTemplate.opsForHash().get(Objects.requireNonNull(readyKey), Objects.requireNonNull(nickname));
        Boolean currentReady = Boolean.parseBoolean(readyStr);

        redisTemplate.opsForHash().put(readyKey, nickname, Objects.requireNonNull(String.valueOf(!currentReady)));

        broadcastRoomDetail(roomId);
    }

    @Transactional
    public void leaveRoom(@NonNull Long roomId, String email) {
        String nickname = getNickname(email);
        
        // 1. 유저의 Redis 매핑을 '먼저' 지워서 이탈 방지 가드에서 해방시킴
        redisTemplate.delete(USER_ROOM_KEY + nickname);
        String roomMembersKey = String.format(ROOM_MEMBERS_KEY, roomId);
        String roomReadyKey = String.format(ROOM_READY_KEY, roomId);
        
        redisTemplate.opsForSet().remove(Objects.requireNonNull(roomMembersKey), nickname);
        redisTemplate.opsForHash().delete(Objects.requireNonNull(roomReadyKey), nickname);

        GameRoom room = gameRoomRepository.findById(roomId).orElse(null);
        if (room == null) return; // 이미 방이 사라졌다면 종료

        room.leave(); // DB 인원수 감소

        sendRoomMessage(roomId, "SYSTEM", room.getGameType(), GameMessage.MessageType.TALK, 
                            nickname + "님이 퇴장하셨습니다.", room.getCurrentPlayers());

        // 2. 남은 인원 확인
        Set<Object> remainingMembers = redisTemplate.opsForSet().members(roomMembersKey);

        if (remainingMembers == null || remainingMembers.isEmpty()) {
            // 인원이 없으면 방 논리 삭제
            room.delete();
            gameRoomRepository.save(room);
            redisTemplate.delete(roomMembersKey);
            redisTemplate.delete(roomReadyKey);
        } else {
            // 남은 인원이 있으면 방장 위임 로직
            if (room.getHostNickname().equals(nickname)) {
                String newHost = remainingMembers.stream().map(String::valueOf).findFirst().get();
                room.setHostNickname(newHost);

                sendRoomMessage(roomId, "SYSTEM", room.getGameType(), GameMessage.MessageType.TALK, 
                                    newHost + "님이 새로운 방장이 되었습니다.", room.getCurrentPlayers());
            }
            broadcastRoomDetail(roomId);
        }
        broadcastRoomList();
    }

    @Transactional
    public void startGame(@NonNull Long roomId, String email) {
        String hostNickname = getNickname(email);

        GameRoom room = gameRoomRepository.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("방을 찾을 수 없습니다."));

        // 방장 권한 체크
        if (!room.getHostNickname().equals(hostNickname)) {
            throw new IllegalStateException("방장만 게임을 시작할 수 있습니다.");
        }

        if (room.getCurrentPlayers() < 2) { // 예시: 최소 2명 이상
            throw new IllegalStateException("최소 2명 이상의 플레이어가 필요합니다.");
        }

        // 전원 준비 완료 체크
        String readyKey = String.format(ROOM_READY_KEY, roomId);
        // 모든 참여자의 준비 상태 가져오기
        List<Object> readyStates = redisTemplate.opsForHash().values(Objects.requireNonNull(readyKey));
        
        boolean allReady = readyStates.stream()
                .allMatch(state -> "true".equals(String.valueOf(state)));

        if (!allReady) {
            throw new IllegalStateException("모든 플레이어가 준비 상태여야 합니다.");
        }

        Set<Object> members = redisTemplate.opsForSet().members(Objects.requireNonNull(String.format(ROOM_MEMBERS_KEY, roomId)));
        List<String> participants = Objects.requireNonNull(members).stream().map(String::valueOf).toList();

        GameEngine engine = gameEngines.get(room.getGameType());
        if (engine == null) throw new IllegalStateException("지원하지 않는 게임 타입입니다.");

        // 2. 엔진을 통해 게임 생성 및 ID 획득
        Long gameId = engine.startGame(room, participants);

        for (String nickname : participants) {
            redisTemplate.opsForValue().set(USER_ROOM_KEY + nickname, Objects.requireNonNull(roomId.toString()), 24, TimeUnit.HOURS);
        }

        // 방 상태 업데이트
        room.start();
        room.setCurrentGameId(gameId); // 엔티티에 저장

        // 모든 참가자에게 실시간 알림
        sendRoomMessage(roomId, "SYSTEM", room.getGameType(), GameMessage.MessageType.TALK, "게임이 곧 시작됩니다!", room.getCurrentPlayers());

        // 시작 시그널
        GameMessage startSignal = GameMessage.builder()
                .type(GameMessage.MessageType.START)
                .roomId(roomId)
                .sender("SYSTEM")
                .message(String.valueOf(gameId))
                .gameType(room.getGameType())
                .build();
        // 게임 시작 시 필요한 추가 브로드캐스트 (예: 게임 페이지 이동 신호)
        messagingTemplate.convertAndSend("/topic/room/" + roomId, Objects.requireNonNull(startSignal));
    }

    public void sendChatMessage(GameMessage message) {
        messagingTemplate.convertAndSend("/topic/room/" + message.getRoomId(), message);
    }

    private void sendRoomMessage(Long roomId, String sender, GameType gameType, GameMessage.MessageType type, String message, int currentPlayers) {
        GameMessage gameMessage = GameMessage.builder()
                .type(type)
                .roomId(roomId)
                .sender(sender)
                .message(message)
                .currentPlayers(currentPlayers)
                .gameType(gameType)
                .build();
        messagingTemplate.convertAndSend("/topic/room/" + roomId, Objects.requireNonNull(gameMessage));
    }

    @Transactional
    private String getNickname(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다.")).getNickname();
    }

    // 공통 로직 분리 (DTO 생성 전담)
    private RoomDetailResponse createRoomDetailResponse(@NonNull Long roomId) {
        GameRoom room = gameRoomRepository.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 방입니다."));

        Long currentGameId = room.getCurrentGameId();

        Set<Object> members = redisTemplate.opsForSet().members(Objects.requireNonNull(String.format(ROOM_MEMBERS_KEY, roomId)));
        String readyKey = String.format(ROOM_READY_KEY, roomId);

        List<PlayerInfoResponse> playerInfos = (members != null) ? members.stream().map(obj -> {
            String memberNickname = (String) obj;
            User user = userRepository.findByNickname(memberNickname)
                    .orElseThrow(() -> new IllegalArgumentException("유저 정보를 찾을 수 없습니다."));
            
            UserStat stat = userStatRepository.findByUserAndGameType(user, room.getGameType())
                    .orElseThrow(() -> new IllegalArgumentException("유저 스텟 정보를 찾을 수 없습니다."));
            
            String readyStr = (String) redisTemplate.opsForHash().get(Objects.requireNonNull(readyKey), Objects.requireNonNull(memberNickname));
            boolean isReady = Boolean.parseBoolean(readyStr);

            return PlayerInfoResponse.builder()
                    .nickname(memberNickname)
                    .mmr(stat.getMmr())
                    .isReady(Boolean.TRUE.equals(isReady))
                    .isHost(memberNickname.equals(room.getHostNickname()))
                    .build();
        }).toList() : List.of();

        return RoomDetailResponse.builder()
                .roomId(roomId)
                .title(room.getTitle())
                .status(room.getStatus())
                .gameType(room.getGameType())
                .currentGameId(currentGameId)
                .players(playerInfos)
                .build();
    }

    // 실시간 브로드캐스트는 위 메서드를 호출만 함
    private void broadcastRoomDetail(@NonNull Long roomId) {
        RoomDetailResponse detail = createRoomDetailResponse(roomId);
        messagingTemplate.convertAndSend("/topic/room/" + roomId, Objects.requireNonNull(detail));
    }

    private void broadcastRoomList() {
        // 트랜잭션이 활성화되어 있다면 커밋된 후에 실행하도록 등록
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    List<GameRoomResponse> rooms = getAllWaitingRooms();
                    messagingTemplate.convertAndSend("/topic/rooms", Objects.requireNonNull(rooms));
                }
            });
        } else {
            // 트랜잭션이 없는 상태라면 바로 실행
            List<GameRoomResponse> rooms = getAllWaitingRooms();
            messagingTemplate.convertAndSend("/topic/rooms", Objects.requireNonNull(rooms));
        }
    }

    // 3. 컨트롤러용 상세 조회도 위 메서드를 호출만 함
    @Transactional
    public RoomDetailResponse getRoomDetail(@NonNull Long roomId) {
        return createRoomDetailResponse(roomId);
    }
}
