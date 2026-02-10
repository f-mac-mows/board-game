package mows.board.game.rummikub;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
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
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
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

        game.setTilePool(serialize(totalPool));
        RummikubGame savedGame = gameRepository.save(game);
        
        startTurnTimer(room.getId(), savedGame);
        return savedGame.getId();
    }

    private void startTurnTimer(Long roomId, RummikubGame game) {
        // [수정] 턴 시작 시점의 바닥 상태(좌표 포함)를 Redis에 저장
        List<RummikubBoardTile> currentBoard = boardTileRepository.findByGameId(game.getId());
        List<RummikubBoardTileRequest> boardDtos = convertToDtos(currentBoard);

        redisTemplate.opsForValue().set(SNAPSHOT_KEY + roomId, serialize(boardDtos), 20, TimeUnit.MINUTES);
        redisTemplate.opsForValue().set(TIMER_KEY + roomId, "running", 9999, TimeUnit.SECONDS);
    }

    @Transactional
    public void drawTile(Long roomId, String nickname) {
        RummikubGame game = gameRepository.findGameDetail(roomId).orElseThrow();
        List<RummikubTile> pool = deserializeTiles(game.getTilePool());
        if (pool.isEmpty()) throw new GameException(GameErrorCode.BAD_REQUEST);

        RummikubTile drawn = pool.remove(0);
        RummikubPlayer player = playerRepository.findByGameIdAndNickname(game.getId(), nickname).orElseThrow();
        
        List<RummikubTile> hand = deserializeTiles(player.getHandTiles());
        hand.add(drawn);

        game.setTilePool(serialize(pool));
        player.setHandTiles(serialize(hand));

        saveRummikubLog(game, nickname, LogAction.DRAW_TILE, drawn.getId(), null, 
        nickname + "님이 타일을 한 장 뽑았습니다.");

        completeTurn(game, RummikubEvent.EventType.TURN_CHANGED, nickname);
    }

    @Transactional
    public void submitTurn(Long roomId, RummikubSubmitRequest request) {
        RummikubGame game = gameRepository.findGameDetail(roomId)
                .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND));

        // 1. 턴 권한 확인
        if (!game.getCurrentTurnNickname().equals(request.getNickname())) {
            throw new GameException(GameErrorCode.BAD_REQUEST, "당신의 턴이 아닙니다.");
        }

        // 2. 플레이어 및 데이터 준비
        RummikubPlayer player = playerRepository.findByGameIdAndNickname(game.getId(), request.getNickname())
                .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND));

        // [서버 기준 데이터 추출]
        List<RummikubTile> serverOriginalHand = deserializeTiles(player.getHandTiles());
        List<RummikubBoardTile> serverOriginalBoard = boardTileRepository.findByGameId(game.getId());
        
        // 클라이언트가 제출한 전체 바닥 타일 ID 셋
        Set<Integer> submittedTileIds = request.getBoardTiles().stream()
                .map(RummikubBoardTileRequest::getTileId)
                .collect(Collectors.toSet());

        // 3. 🔥 핵심 로직: 서버 기준으로 새로운 손패 계산
        // "기존 내 손패 중에, 제출된 보드판 리스트에 포함된 타일은 제거한다."
        List<RummikubTile> calculatedNewHand = serverOriginalHand.stream()
                .filter(tile -> !submittedTileIds.contains(tile.getId()))
                .collect(Collectors.toList());

        // 4. 무결성 검증 (강화형)
        // (서버 Hand + 서버 Board)의 ID 집합과 (클라이언트 Hand + 클라이언트 Board)의 ID 집합이 일치하는지 확인
        validateTileIntegrityStrict(game, request);

        // 5. 룰 검증 (Validator)
        List<RummikubBoardTile> boardEntities = request.getBoardTiles().stream()
                .map(req -> req.toEntity(game))
                .toList();

        if (!validator.validateTable(boardEntities)) {
            throw new GameException(GameErrorCode.INVALID_COMBINATION, "유효하지 않은 타일 조합입니다.");
        }

        // 6. 첫 등록(Initial Meld) 30점 검증
        if (!player.isHasMelded()) {
            Set<Integer> originalBoardIds = serverOriginalBoard.stream()
                    .map(RummikubBoardTile::getTileId)
                    .collect(Collectors.toSet());

            if (!validator.validateInitialMeld(boardEntities, originalBoardIds)) {
                throw new GameException(GameErrorCode.INSUFFICIENT_SCORE, "첫 등록은 30점 이상이어야 합니다.");
            }
            player.setHasMelded(true);
        }

        // 7. DB 최종 반영
        // 클라이언트의 newHand를 쓰지 않고, 서버가 계산한 calculatedNewHand를 저장합니다.
        syncBoardTiles(game, request.getBoardTiles());
        player.setHandTiles(serialize(calculatedNewHand)); 
        
        redisTemplate.delete(SNAPSHOT_KEY + roomId);

        // 8. 종료 및 턴 교체
        if (calculatedNewHand.isEmpty()) {
            processGameEnd(game, player);
        } else {
            completeTurn(game, RummikubEvent.EventType.TURN_CHANGED, request.getNickname());
        }
    }

    private void syncBoardTiles(RummikubGame game, List<RummikubBoardTileRequest> requests) {
        boardTileRepository.deleteByGameId(game.getId());
        List<RummikubBoardTile> entities = requests.stream()
                .map(req -> req.toEntity(game))
                .toList();
        boardTileRepository.saveAll(entities);
        boardTileRepository.flush();
    }

    /**
     * 실시간 좌표 브로드캐스트 최적화
     * (Tip: DB 저장은 생략하고 소켓 전파만 수행하는 별도 경로 추천)
     */
    @Transactional
    public void recordTileMove(Long roomId, String nickname, RummikubMoveRequest move) {
        // DTO를 사용하여 가독성과 안정성 확보
        RummikubDragResponse dragData = RummikubDragResponse.builder()
                .nickname(nickname)
                .tileId(move.getTileId())
                .setId(move.getSetId()) // Long 타입
                .x(move.getToX())
                .y(move.getToY())
                .build();

        messagingTemplate.convertAndSend("/topic/game/RUMMIKUB/" + roomId, dragData);
    }

    /**
     * 배치 이동 기록 및 브로드캐스트
     */
    @Transactional
    public void recordBatchMove(Long roomId, String nickname, RummikubBatchMoveRequest request) {
        RummikubGame game = gameRepository.findGameDetail(roomId)
                .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND));

        RummikubBatchMoveResponse batchData = RummikubBatchMoveResponse.builder()
            .nickname(nickname)
            .updates(request.getUpdates())
            .build();

        // 1. DB 일괄 업데이트
        for (RummikubMoveRequest move : request.getUpdates()) {
            boardTileRepository.updateTileLocation(
                game.getId(), 
                move.getTileId(), 
                move.getToX(), 
                move.getToY(),
                move.getSetId() // DTO에 setId 필드가 있어야 함
            );
        }

        // 2. 다른 유저들에게 "그룹 이동" 사실 브로드캐스트
        messagingTemplate.convertAndSend("/topic/game/RUMMIKUB/" + roomId, batchData);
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

    private void completeTurn(RummikubGame game, RummikubEvent.EventType type, String sender) {
        passTurn(game);
        startTurnTimer(game.getGameRoom().getId(), game);
        broadcastGameState(game, type, sender);
    }

    private void passTurn(RummikubGame game) {
        // 1. 현재 턴인 플레이어 찾기
        RummikubPlayer currentPlayer = game.getPlayers().stream()
                .filter(p -> p.getNickname().equals(game.getCurrentTurnNickname()))
                .findFirst()
                .orElse(null);

        if (currentPlayer == null) return;

        // 2. 다음 turnOrder 계산
        int nextOrder = (currentPlayer.getTurnOrder() + 1) % game.getPlayers().size();

        // 3. 해당 turnOrder를 가진 플레이어의 닉네임을 찾아서 세팅
        RummikubPlayer nextPlayer = game.getPlayers().stream()
                .filter(p -> p.getTurnOrder() == nextOrder)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("다음 순서의 플레이어를 찾을 수 없습니다."));

        game.setCurrentTurnNickname(nextPlayer.getNickname());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getGameSyncData(Long roomId) {
        RummikubGame game = gameRepository.findGameDetail(roomId).orElseThrow();
        Map<String, Object> syncData = new HashMap<>();
        
        // [수정] 좌표 기반 바닥 타일 조회
        List<RummikubBoardTile> tableTiles = boardTileRepository.findByGameId(game.getId());
        List<RummikubBoardTileRequest> tableDtos = convertToDtos(tableTiles);

        List<Map<String, Object>> playersInfo = game.getPlayers().stream().map(p -> {
            Map<String, Object> pMap = new HashMap<>();
            pMap.put("nickname", p.getNickname());
            pMap.put("handCount", deserializeTiles(p.getHandTiles()).size());
            pMap.put("isHasMelded", p.isHasMelded());
            return pMap;
        }).toList();

        syncData.put("table", tableDtos);
        syncData.put("players", playersInfo);
        syncData.put("currentTurn", game.getCurrentTurnNickname());
        syncData.put("status", game.getStatus());
        syncData.put("tilePoolCount", deserializeTiles(game.getTilePool()).size());

        return syncData;
    }

    // --- JSON Utility ---
    private String serialize(Object obj) {
        try { return objectMapper.writeValueAsString(obj); }
        catch (Exception e) { throw new RuntimeException(e); }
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
    private void validateTileIntegrityStrict(RummikubGame game, RummikubSubmitRequest request) {
        // ID별 개수를 카운트하여 중복 타일 조작 차단
        Map<Integer, Long> serverCounts = new HashMap<>();
        
        // 1. 서버 바닥 타일 카운트
        boardTileRepository.findByGameId(game.getId())
                .forEach(t -> serverCounts.merge(t.getTileId(), 1L, Long::sum));
        
        // 2. 서버 플레이어 손패 카운트
        RummikubPlayer player = playerRepository.findByGameIdAndNickname(game.getId(), request.getNickname())
                .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND));
        deserializeTiles(player.getHandTiles())
                .forEach(t -> serverCounts.merge(t.getId(), 1L, Long::sum));

        // 3. 클라이언트 제출 데이터 카운트
        Map<Integer, Long> clientCounts = new HashMap<>();
        request.getBoardTiles().forEach(t -> clientCounts.merge(t.getTileId(), 1L, Long::sum));
        request.getNewHand().forEach(t -> clientCounts.merge(t.getId(), 1L, Long::sum));

        // 4. 전수 비교
        if (!serverCounts.equals(clientCounts)) {
            throw new GameException(GameErrorCode.BAD_REQUEST, "타일 구성이 서버 상태와 일치하지 않습니다.");
        }
    }

    /**
     * 복기 최적화 로그 저장 메서드
     */
    private void saveRummikubLog(RummikubGame game, String nickname, LogAction action, Integer tileId, List<Integer> tileIds, String memo) {
        // 1. 현재 DB에 저장된(방금 sync된) 바닥 상태를 가져와 스냅샷 생성
        List<RummikubBoardTile> currentBoard = boardTileRepository.findByGameId(game.getId());
        String snapshot = serialize(convertToDtos(currentBoard));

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
                
        logRepository.save(log);
    }

    /**
     * [에러 해결] 게임 종료 처리
     */
    @Transactional
    protected void processGameEnd(RummikubGame game, RummikubPlayer winnerPlayer) {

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

        // 4. 전적 기록을 위한 상세 스코어 생성 (남은 타일 합 계산)
        Map<String, Object> scoreDetails = new HashMap<>();
        for (RummikubPlayer p : game.getPlayers()) {
            List<RummikubTile> hand = deserializeTiles(p.getHandTiles());
            
            // 페널티 계산: 일반 숫자는 합산, 조커는 특수 페널티(50점) 부여
            int penaltyScore = hand.stream()
                    .mapToInt(t -> {
                        if (t.getNumber() == 0) return 50; // 조커 페널티 강화
                        return t.getNumber();
                    })
                    .sum();
            
            scoreDetails.put(p.getNickname() + "_penalty", penaltyScore);
        }

        // 5. MongoDB 전적 기록 (보상형 광고/복기 데이터 근거)
        gameHistoryService.recordGame(
            game.getId(),
            GameType.RUMMIKUB,
            participants.stream().map(User::getId).toList(),
            winner != null ? winner.getId() : null,
            scoreDetails
        );

        // 6. 방 및 유저 세션 초기화 (Room - Game 분리 구조 핵심)
        GameRoom room = game.getGameRoom();
        if (room != null) {
            room.backToWaiting(); // 방 상태를 WAITING으로 변경
            gameRoomRepository.save(room);

            String readyKey = String.format("room:%d:ready", room.getId());
            
            for (RummikubPlayer player : game.getPlayers()) {
                String nickname = player.getNickname();
                
                // 유저 위치 정보를 '게임 ID'에서 다시 '방 번호'로 복구
                redisTemplate.opsForValue().set("user_at_room:" + nickname, String.valueOf(room.getId()), 24, TimeUnit.HOURS);
                
                // 준비 상태 초기화
                redisTemplate.opsForHash().put(readyKey, nickname, "false");
            }
        }

        // 7. 복기용 최종 로그 저장
        saveRummikubLog(game, winnerNickname, LogAction.GAME_END, null, null, "게임종료. 승자: " + winnerNickname);

        // 8. Redis 정리
        redisTemplate.delete(SNAPSHOT_KEY + room.getId());
        redisTemplate.delete(TIMER_KEY + room.getId());
        
        // 9. 결과 브로드캐스트
        for (RummikubPlayer player : game.getPlayers()) {
            User user = userRepository.findByNickname(player.getNickname()).orElseThrow();
            messagingTemplate.convertAndSendToUser(user.getEmail(), "/queue/game", 
                RummikubEvent.builder()
                    .type(RummikubEvent.EventType.GAME_OVER)
                    .data(buildResultResponse(game, winnerNickname))
                    .build());
        }
    }

    private void broadcastGameState(RummikubGame game, RummikubEvent.EventType type, String sender) {
        Long ttl = redisTemplate.getExpire(TIMER_KEY + game.getGameRoom().getId(), TimeUnit.SECONDS);
        List<RummikubBoardTileRequest> tableDtos = convertToDtos(boardTileRepository.findByGameId(game.getId()));
        List<RummikubTile> pool = deserializeTiles(game.getTilePool());

        // 1. 플레이어 공통 정보 생성
        List<RummikubPlayerInfoDto> players = game.getPlayers().stream()
            .map(p -> RummikubPlayerInfoDto.builder()
                .nickname(p.getNickname())
                .handCount(deserializeTiles(p.getHandTiles()).size())
                .isHasMelded(p.isHasMelded())
                .build())
            .toList();

        // 2. 각 접속 유저별로 맞춤형 데이터 전송
        for (RummikubPlayer player : game.getPlayers()) {
            User user = userRepository.findByNickname(player.getNickname())
                .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND));

            RummikubStatusResponse status = RummikubStatusResponse.builder()
                    .boardTiles(tableDtos)
                    .myHand(deserializeTiles(player.getHandTiles())) // 본인 손패 포함!
                    .nextTurn(game.getCurrentTurnNickname())
                    .tilePoolCount(pool.size())
                    .players(players)
                    .build();

            RummikubEvent event = RummikubEvent.builder()
                    .type(type)
                    .sender(sender)
                    .roomId(game.getGameRoom().getId())
                    .remainingSeconds(ttl != null && ttl > 0 ? ttl : 0)
                    .nextTurn(game.getCurrentTurnNickname())
                    .data(status) // Map 대신 DTO 주입
                    .build();

            // 공통 토픽이 아닌 유저별 큐로 전송하여 본인 손패를 안전하게 전달
            messagingTemplate.convertAndSendToUser(user.getEmail(), "/queue/game", event);
        }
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