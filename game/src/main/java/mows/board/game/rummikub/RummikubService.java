package mows.board.game.rummikub;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mows.board.game.entity.BaseGameLog;
import mows.board.game.entity.GameRoom;
import mows.board.game.entity.User;
import mows.board.game.exception.GameException;
import mows.board.game.repository.GameLogRepository;
import mows.board.game.repository.GameRoomRepository;
import mows.board.game.repository.UserRepository;
import mows.board.game.rummikub.entity.RummikubBoardTile;
import mows.board.game.rummikub.entity.RummikubGame;
import mows.board.game.rummikub.entity.RummikubPlayer;
import mows.board.game.rummikub.repository.RummikubBoardTileRepository;
import mows.board.game.rummikub.repository.RummikubGameRepository;
import mows.board.game.rummikub.repository.RummikubPlayerRepository;
import mows.board.game.service.GameEngine;
import mows.board.game.service.GameHistoryService;
import mows.board.game.service.GameService;
import mows.board.game.type.GameErrorCode;
import mows.board.game.type.GameStatus;
import mows.board.game.type.GameType;
import mows.board.game.type.LogAction;
import mows.board.game.util.RummikubCalculator;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.lang.NonNull;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RummikubService implements GameEngine {

    private final RummikubGameRepository gameRepository;
    private final RummikubPlayerRepository playerRepository;
    private final RummikubBoardTileRepository boardTileRepository;
    private final GameRoomRepository gameRoomRepository;
    private final UserRepository userRepository;
    private final RummikubValidator validator;
    private final GameService gameService;
    private final RedisTemplate<String, Object> redisTemplate;
    private final SimpMessagingTemplate messagingTemplate;
    private final ObjectMapper objectMapper;
    private final GameLogRepository logRepository;
    private final GameHistoryService gameHistoryService;

    private static final String TIMER_KEY = "rummikub:timer:";
    private static final String SNAPSHOT_KEY = "rummikub:snapshot:";

    @Override
    public GameType getSupportedGameType() {
        return GameType.RUMMIKUB;
    }

    @Override
    @Transactional
    public Long startGame(GameRoom room, List<String> participants) {
        // 1. 참여자 리스트 복사 후 셔플
        List<String> shuffled = new ArrayList<>(participants);
        Collections.shuffle(shuffled);
        List<RummikubTile> totalPool = RummikubCalculator.generateInitialTiles();
        
        RummikubGame game = RummikubGame.builder()
                .gameRoom(room)
                .currentTurnNickname(shuffled.get(0))
                .status(GameStatus.IN_PROGRESS)
                .build();
        
        for (int i = 0; i < shuffled.size(); i++) {

            String nickname = shuffled.get(i);
            List<RummikubTile> hand = new ArrayList<>();
            for (int j = 0; j < 14; j++) {
                hand.add(totalPool.remove(0));
            }
            
            RummikubPlayer player = RummikubPlayer.builder()
                    .game(game)
                    .nickname(nickname)
                    .handTiles(serialize(hand))
                    .hasMelded(false)
                    .turnOrder(i)
                    .build();
            game.getPlayers().add(player);
        }


        game.setTilePool(serialize(Objects.requireNonNull(totalPool)));
        RummikubGame savedGame = gameRepository.save(Objects.requireNonNull(game));
        gameRepository.flush();
        
        startTurnTimer(room.getId(), savedGame);
        return savedGame.getId();
    }

    private void startTurnTimer(Long roomId, RummikubGame game) {
        // 1. game.getId() 호출 전 game 객체 자체의 null 체크 (어노테이션이 보장하지만 명시적 체크)
        Long gameId = Objects.requireNonNull(game.getId(), "Game ID cannot be null");

        // 2. 현재 보드 상태 조회 및 DTO 변환
        List<RummikubBoardTile> currentBoard = boardTileRepository.findByGameId(gameId);
        
        // 3. 변환된 리스트가 null일 경우 빈 리스트로 방어
        List<RummikubBoardTileRequest> boardDtos = Optional.ofNullable(convertToDtos(currentBoard))
                .orElse(Collections.emptyList());

        // 4. Redis 저장 (roomId가 null이 아님을 보장)
        String snapshotKey = SNAPSHOT_KEY + roomId;
        String timerKey = TIMER_KEY + roomId;

        if (boardDtos != null ) {
            redisTemplate.opsForValue().set(snapshotKey, serialize(boardDtos), 20, TimeUnit.MINUTES);
        }
        redisTemplate.opsForValue().set(timerKey, "running", 9999, TimeUnit.SECONDS);
    }

    /**
     * 타일 뽑기 (API 응답 기반)
     */
    @Transactional
    public Map<String, Object> drawTile(Long roomId, String nickname) {
        RummikubGame game = gameRepository.findGameDetail(roomId)
            .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND));
        
        // 1. 드로우 로직
        List<RummikubTile> pool = deserializeTiles(game.getTilePool());
        if (pool.isEmpty()) throw new GameException(GameErrorCode.BAD_REQUEST, "뽑을 타일이 없습니다.");
        
        RummikubTile drawn = pool.remove(0);
        
        RummikubPlayer player = playerRepository.findByGameIdAndNickname(game.getId(), nickname)
            .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND));

        List<RummikubTile> hand = deserializeTiles(player.getHandTiles());
        hand.add(drawn);

        // 2. 상태 저장
        game.setTilePool(serialize(pool));
        player.setHandTiles(serialize(hand));
        saveRummikubLog(game, nickname, LogAction.DRAW_TILE, drawn.getId(), null, nickname + "님이 타일을 한 장 뽑았습니다.");

        // 3. 턴 교체 및 타이머 갱신
        passTurn(game);
        startTurnTimer(roomId, game);
        
        // 4. 소켓: 타인에게 신호만 (REFRESH_SIGNAL)
        sendRefreshSignal(roomId, nickname);

        // 5. 응답: 본인에게 최신 데이터 반환
        return getGameSyncData(roomId);
    }

    /**
     * 턴 제출 (API 응답 기반) - 검증 로직 강화 버전
     */
    @Transactional
    public Map<String, Object> submitTurn(Long roomId, RummikubSubmitRequest request) {
        RummikubGame game = gameRepository.findGameDetail(roomId)
                .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND));
        RummikubPlayer player = playerRepository.findByGameIdAndNickname(game.getId(), request.getNickname())
                .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND));

        // 1. [검증] 타일 무결성 체크 (해킹 및 데이터 유실 방지)
        List<RummikubBoardTile> currentServerBoard = boardTileRepository.findByGameId(game.getId());
        List<RummikubTile> currentServerHand = deserializeTiles(player.getHandTiles());
        validateTileIntegrityStrict(currentServerBoard, currentServerHand, request);

        // 2. [검증] 제출된 보드판의 모든 세트가 규칙에 맞는지 체크
        List<RummikubBoardTile> submittedEntities = request.getBoardTiles().stream()
                .map(req -> req.toEntity(game))
                .toList();
        
        // RummikubValidator 활용 (조커 포함 로직 작동)
        if (!validator.validateTable(submittedEntities)) {
            throw new GameException(GameErrorCode.INVALID_COMBINATION, "유효하지 않은 타일 조합이 포함되어 있습니다.");
        }

        // 3. [검증] 30점 룰 (Initial Meld)
        if (!player.isHasMelded()) {
            // 기존 바닥에 있던 타일 ID 목록 추출 (빌려쓰기 방지용)
            Set<Integer> existingIds = currentServerBoard.stream()
                    .map(RummikubBoardTile::getTileId)
                    .collect(Collectors.toSet());

            if (!validator.validateInitialMeld(submittedEntities, existingIds)) {
                throw new GameException(GameErrorCode.INVALID_COMBINATION, "첫 등록 시에는 본인의 타일만으로 30점 이상을 제출해야 합니다.");
            }
            player.setHasMelded(true); // 30점 룰 통과 기록
        }

        // 4. 보드 데이터 동기화
        syncBoardTiles(game, request.getBoardTiles());

        // 5. 손패 업데이트 (서버 계산 방식 채택 - 보안 강화)
        Set<Integer> submittedIds = request.getBoardTiles().stream()
                .map(RummikubBoardTileRequest::getTileId)
                .collect(Collectors.toSet());
        
        List<RummikubTile> actualNewHand = currentServerHand.stream()
                .filter(t -> !submittedIds.contains(t.getId()))
                .toList();

        // 아무것도 안내고 제출하는 행위 방지
        // 서버가 가진 기존 손패 개수와 제출 후 남은 손패 개수가 같다면 = 하나도 안 냄
        if (actualNewHand.size() == currentServerHand.size()) {
            throw new GameException(GameErrorCode.BAD_REQUEST, "타일을 최소 한 장 이상 내야 합니다. 낼 타일이 없다면 타일을 뽑아주세요.");
        }
        
        player.setHandTiles(serialize(actualNewHand));

        // DB 반영 (Dirty Checking 보장)
        playerRepository.saveAndFlush(player);
        gameRepository.saveAndFlush(game);

        // 6. [로그] 성공 로그 기록
        saveRummikubLog(game, request.getNickname(), LogAction.TURN_SUBMIT, null, 
                new ArrayList<>(submittedIds), request.getNickname() + "님이 턴을 마쳤습니다.");

        // 7. 후속 처리: 게임 종료 혹은 턴 교체
        if (actualNewHand.isEmpty()) {
            processGameEnd(game, player);
            return Map.of("status", GameStatus.FINISHED);
        } else {
            passTurn(game);
            gameRepository.saveAndFlush(game); // 턴 변경 확정
            
            startTurnTimer(roomId, game); // 타이머 리셋 및 스냅샷 저장
            sendRefreshSignal(roomId, request.getNickname()); // 타 플레이어 통지
            
            return getGameSyncData(roomId);
        }
    }

    /**
     * 단순 신호 전송 (WebSocket 다이어트 핵심)
     */
    private void sendRefreshSignal(Long roomId, String sender) {
        // 1. 최신 동기화 데이터를 가져옴 (누구 턴인지, 남은 시간 등 포함됨)
        Map<String, Object> syncData = getGameSyncData(roomId); 
        
        // 2. 신호의 타입을 REFRESH_SIGNAL로 설정하고 데이터를 실어서 전송
        Map<String, Object> message = new HashMap<>();
        message.put("type", "REFRESH_SIGNAL");
        message.put("sender", sender);
        message.put("data", syncData); // 여기에 currentTurn 정보가 들어있음

        messagingTemplate.convertAndSend("/topic/game/RUMMIKUB/" + roomId, message);
    }

    private void syncBoardTiles(RummikubGame game, List<RummikubBoardTileRequest> requests) {
        boardTileRepository.deleteByGameId(game.getId());
        List<RummikubBoardTile> entities = requests.stream()
                .map(req -> req.toEntity(game))
                .toList();
        boardTileRepository.saveAll(Objects.requireNonNull(entities));
        boardTileRepository.flush();
    }

    /**
     * 실시간 좌표 브로드캐스트 최적화
     */
    @Transactional
    public void recordTileMove(Long roomId, String nickname, RummikubMoveRequest move) {

        // DTO를 사용하여 가독성과 안정성 확보
        RummikubDragResponse dragData = RummikubDragResponse.builder()
                .nickname(nickname)
                .tileId(move.getTileId())
                .tileValue(move.getTileValue())
                .setId(move.getSetId()) // Long 타입
                .x(move.getToX())
                .y(move.getToY())
                .build();

        messagingTemplate.convertAndSend("/topic/game/RUMMIKUB/" + roomId, Objects.requireNonNull(dragData));
    }

    /**
     * 배치 이동 브로드캐스트
     */
    @Transactional
    public void recordBatchMove(Long roomId, String nickname, RummikubBatchMoveRequest request) {
        RummikubBatchMoveResponse batchData = RummikubBatchMoveResponse.builder()
            .nickname(nickname)
            .updates(request.getUpdates())
            .build();

        // 2. 다른 유저들에게 "그룹 이동" 사실 브로드캐스트
        messagingTemplate.convertAndSend("/topic/game/RUMMIKUB/" + roomId, Objects.requireNonNull(batchData));
    }

    @Transactional
    public void handleTimeout(Long roomId) {
        RummikubGame game = gameRepository.findGameDetail(roomId).orElseThrow();
        saveRummikubLog(game, game.getCurrentTurnNickname(), LogAction.TIMEOUT, null, null, "시간 초과로 턴이 무효화되었습니다.");
        String snapshot = (String) redisTemplate.opsForValue().get(SNAPSHOT_KEY + roomId);
        
        if (snapshot != null) {
            // Redis 스냅샷을 통해 좌표 상태 원복
            List<RummikubBoardTileRequest> originalTiles = deserializeBoardTiles(snapshot);
            syncBoardTiles(game, originalTiles);
        }

        drawTile(roomId, game.getCurrentTurnNickname());
    }

    private void passTurn(RummikubGame game) {
        // 1. 현재 턴인 플레이어 찾기
        RummikubPlayer currentPlayer = game.getPlayers().stream()
                .filter(p -> p.getNickname().equals(game.getCurrentTurnNickname()))
                .findFirst()
                .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND, "현재 플레이어를 찾을 수 없습니다."));

        // 2. 다음 turnOrder 계산
        int nextOrder = (currentPlayer.getTurnOrder() + 1) % game.getPlayers().size();

        // 3. 해당 turnOrder를 가진 플레이어의 닉네임을 찾아서 세팅
        RummikubPlayer nextPlayer = game.getPlayers().stream()
                .filter(p -> p.getTurnOrder() == nextOrder)
                .findFirst()
                .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND, "다음 순서의 플레이어를 찾을 수 없습니다."));

        game.setCurrentTurnNickname(nextPlayer.getNickname());
    }

    /**
     * 공통 동기화 데이터 생성
     * 이제 이 메서드가 API 응답 본문을 만드는데 핵심적인 역할을 합니다.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getGameSyncData(Long roomId) {
        RummikubGame game = gameRepository.findGameDetail(roomId)
            .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND, 
                "해당 방의 게임 정보를 찾을 수 없습니다. (RoomID: " + roomId + ")"));
                
        Map<String, Object> syncData = new HashMap<>();
        
        // 보드 정보
        syncData.put("table", convertToDtos(boardTileRepository.findByGameId(game.getId())));
        
        // 플레이어 요약
        List<Map<String, Object>> players = game.getPlayers().stream().map(p -> {
            Map<String, Object> m = new HashMap<>();
            m.put("nickname", p.getNickname());
            m.put("handCount", deserializeTiles(p.getHandTiles()).size());
            m.put("isHasMelded", p.isHasMelded());
            return m;
        }).toList();

        syncData.put("players", players);
        syncData.put("currentTurn", game.getCurrentTurnNickname());
        syncData.put("tilePoolCount", deserializeTiles(game.getTilePool()).size());
        
        Long ttl = Optional.ofNullable(redisTemplate.getExpire(TIMER_KEY + roomId, TimeUnit.SECONDS))
                .filter(t -> t > 0)
                .orElse(0L);
        syncData.put("remainingSeconds", ttl);

        return syncData;
    }

    /**
     * 특정 유저의 손패만 조회
     */
    @Transactional(readOnly = true)
    public List<RummikubTile> getPlayerHand(Long roomId, String nickname) {
        RummikubGame game = gameRepository.findGameDetail(roomId)
                .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND));

        RummikubPlayer player = playerRepository.findByGameIdAndNickname(game.getId(), nickname)
                .orElseThrow();
        return deserializeTiles(player.getHandTiles());
    }

    // --- JSON Utility ---
    @NonNull // 🚩 반환 값도 절대 null이 아님을 명시
    private String serialize(@NonNull Object obj) {
        try {
            // 결과값을 변수에 담아 명시적으로 null 체크 후 반환
            String json = objectMapper.writeValueAsString(obj);
            return Objects.requireNonNull(json, "Serialization result is null");
        } catch (Exception e) {
            log.error("JSON Serialization Error: {}", e.getMessage());
            throw new RuntimeException("직렬화 실패", e);
        }
    }

    public List<RummikubTile> deserializeTiles(String json) {
        try { return objectMapper.readValue(json, new TypeReference<>() {}); }
        catch (Exception e) { return new ArrayList<>(); }
    }

    private List<RummikubBoardTileRequest> deserializeBoardTiles(String json) {
        try { return objectMapper.readValue(json, new TypeReference<>() {}); }
        catch (Exception e) { return new ArrayList<>(); }
    }

    /**
     * 🔥 초강력 타일 무결성 검증
     * 서버 DB에 저장된 타일 리스트와 클라이언트가 보낸 리스트의 ID 구성을 전수 조사합니다.
     */
    @SuppressWarnings("null")
    private void validateTileIntegrityStrict(List<RummikubBoardTile> serverBoard, 
                                        List<RummikubTile> serverHand, 
                                        RummikubSubmitRequest request) {
        Map<Integer, Integer> serverMap = new HashMap<>();
        serverBoard.forEach(t -> serverMap.merge(t.getTileId(), 1, Integer::sum));
        serverHand.forEach(t -> serverMap.merge(t.getId(), 1, Integer::sum));

        Map<Integer, Integer> clientMap = new HashMap<>();
        request.getBoardTiles().forEach(t -> clientMap.merge(t.getTileId(), 1, Integer::sum));
        request.getNewHand().forEach(t -> clientMap.merge(t.getId(), 1, Integer::sum));

        if (!serverMap.equals(clientMap)) {
            // 서버 로그에 상세 정보 기록
            log.error("무결성 실패 - 서버 타일수: {}, 클라이언트 타일수: {}", serverMap.size(), clientMap.size());
            throw new GameException(GameErrorCode.BAD_REQUEST, "타일 구성 정보가 일치하지 않습니다. (해킹 혹은 데이터 유실 의심)");
        }
    }

    /**
     * 복기 최적화 로그 저장 메서드
     */
    private void saveRummikubLog(RummikubGame game, String nickname, LogAction action, Integer tileId, List<Integer> tileIds, String memo) {
        // 1. 현재 DB에 저장된(방금 sync된) 바닥 상태를 가져와 스냅샷 생성
        List<RummikubBoardTile> currentBoard = boardTileRepository.findByGameId(game.getId());
        String snapshot = serialize(Objects.requireNonNull(convertToDtos(Objects.requireNonNull(currentBoard))));

        // 2. 로그 빌드 및 저장
        RummikubGameLog log = RummikubGameLog.builder()
                .gameId(game.getId())
                .gameType(GameType.RUMMIKUB)
                .nickname(nickname)
                .action(action)
                .tileId(tileId)
                .tileIds(tileIds)
                .boardSnapshot(snapshot) // 복기의 핵심 데이터
                .memo(memo)
                .timestamp(LocalDateTime.now())
                .build();
                
        logRepository.save(Objects.requireNonNull(log));
    }

    /**
     * [에러 해결] 게임 종료 처리
     */
    @Transactional
    protected void processGameEnd(RummikubGame game, RummikubPlayer winnerPlayer) {
        Long gameId = Optional.ofNullable(game.getId()).orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND, "게임 ID를 찾을 수 없습니다."));
        // 1. 승자 및 상태 결정
        String winnerNickname = (winnerPlayer != null) ? winnerPlayer.getNickname() : "DRAW";
        game.setStatus(GameStatus.FINISHED);

        // 2. 참여자 리스트 및 승자 엔티티 준비
        List<User> participants = game.getPlayers().stream()
                .map(p -> userRepository.findByNickname(p.getNickname())
                        .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND)))
                .toList();

        User winner = winnerNickname.equals("DRAW") ? null : 
                userRepository.findByNickname(winnerNickname).orElse(null);

        // 3. 공통 게임 엔진 호출 (MMR, 보상, 레벨업 등 처리)
        gameService.processCommonGameEnd(GameType.RUMMIKUB, participants, winner);

        RummikubResultResponse resultResponse = buildResultResponse(game, winnerNickname);

        // 4. 모든 플레이어에게 게임 종료 및 결과 브로드캐스트
        messagingTemplate.convertAndSend("/topic/game/RUMMIKUB/" + game.getGameRoom().getId(), 
            Objects.requireNonNull(RummikubEvent.builder()
                .type(RummikubEvent.EventType.GAME_OVER)
                .data(resultResponse)
                .build()));

        Map<String, Object> scoreMap = objectMapper.convertValue(resultResponse, new TypeReference<>() {});
        
        // 5. MongoDB 전적 기록 (보상형 광고/복기 데이터 근거)
        gameHistoryService.recordGame(
            gameId,
            GameType.RUMMIKUB,
            participants.stream().map(User::getId).toList(),
            winner != null ? winner.getId() : null,
            scoreMap
        );

        // 6. 방 및 유저 세션 초기화 (Room - Game 분리 구조 핵심)
        GameRoom room = Optional.ofNullable(game.getGameRoom())
            .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND, "방을 찾을 수 없습니다."));

        room.backToWaiting(); // 방 상태를 WAITING으로 변경
        gameRoomRepository.save(room);

        String readyKey = String.format("room:%d:ready", room.getId());
        
        for (RummikubPlayer player : game.getPlayers()) {
            String nickname = player.getNickname();
            
            // 유저 위치 정보를 '게임 ID'에서 다시 '방 번호'로 복구
            redisTemplate.opsForValue().set("user_at_room:" + nickname, Objects.requireNonNull(String.valueOf(room.getId())), 24, TimeUnit.HOURS);
            
            // 준비 상태 초기화
            redisTemplate.opsForHash().put(Objects.requireNonNull(readyKey), Objects.requireNonNull(nickname), "false");
        }

        // 7. 복기용 최종 로그 저장
        saveRummikubLog(game, winnerNickname, LogAction.GAME_END, null, null, "게임종료. 승자: " + winnerNickname);

        // 8. Redis 정리
        redisTemplate.delete(SNAPSHOT_KEY + Objects.requireNonNull(room.getId()));
        redisTemplate.delete(TIMER_KEY + Objects.requireNonNull(room.getId()));
    }

    @Transactional(readOnly = true)
    public List<RummikubGameLogResponse> getReplay(Long gameId) {
        // 에러 원인: List<BaseGameLog>는 List<RummikubGameLog>로 바로 대입 불가
        List<BaseGameLog> baseLogs = logRepository.findByGameTypeAndGameIdOrderByIdAsc(GameType.RUMMIKUB, gameId);

        return baseLogs.stream()
                .filter(log -> log instanceof RummikubGameLog)
                .map(log -> RummikubGameLogResponse.from((RummikubGameLog) log))
                .toList();
    }

    private RummikubResultResponse buildResultResponse(RummikubGame game, String winnerNickname) {
        List<RummikubPlayerScoreDto> scores = game.getPlayers().stream().map(p -> {
            List<RummikubTile> hand = deserializeTiles(p.getHandTiles());
            int penalty = hand.stream().mapToInt(t -> t.isJoker() ? 30 : t.getNumber()).sum();
            
            return RummikubPlayerScoreDto.builder()
                    .nickname(p.getNickname())
                    .score(penalty)
                    .remainingTiles(hand)
                    .isWinner(p.getNickname().equals(winnerNickname))
                    .build();
        }).toList();

        return RummikubResultResponse.builder()
                .winnerNickname(winnerNickname)
                .gameId(game.getId())
                .finalScores(scores)
                .build();
    }

    /**
     * [추가] 엔티티 리스트를 직렬화 가능한 DTO로 변환하는 유틸리티 메서드
     * Hibernate Proxy 에러를 원천 차단합니다.
     */
    private List<RummikubBoardTileRequest> convertToDtos(List<RummikubBoardTile> entities) {
        return entities.stream()
                .map(t -> {
                    RummikubBoardTileRequest dto = new RummikubBoardTileRequest();
                    dto.setTileId(t.getTileId());
                    dto.setTileValue(t.getTileValue());
                    dto.setX(t.getX());
                    dto.setY(t.getY());
                    dto.setSetId(t.getSetId());
                    return dto;
                })
                .collect(Collectors.toList());
    }
}