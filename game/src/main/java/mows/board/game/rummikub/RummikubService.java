package mows.board.game.rummikub;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import mows.board.game.entity.GameRoom;
import mows.board.game.entity.User;
import mows.board.game.exception.GameException;
import mows.board.game.repository.GameLogRepository;
import mows.board.game.repository.GameRoomRepository;
import mows.board.game.repository.UserRepository;
import mows.board.game.service.GameEngine;
import mows.board.game.service.GameHistoryService;
import mows.board.game.service.GameService;
import mows.board.game.type.GameErrorCode;
import mows.board.game.type.GameStatus;
import mows.board.game.type.GameType;
import mows.board.game.type.LogAction;
import mows.board.game.util.RummikubCalculator;

@Service
@RequiredArgsConstructor
public class RummikubService implements GameEngine {

    private final RummikubGameRepository gameRepository;
    private final RummikubPlayerRepository playerRepository;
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
        // 1. 루미큐브 타일 세트 생성 및 셔플 (106장)
        List<RummikubTile> totalPool = RummikubCalculator.generateInitialTiles();
        
        // 2. 게임 메인 엔티티 생성
        RummikubGame game = RummikubGame.builder()
                .gameRoom(room)
                .currentTurnNickname(participants.get(0))
                .status(GameStatus.IN_PROGRESS)
                .build();
        
        // 3. 플레이어별 초기 핸드(14장) 배분 및 저장
        for (String nickname : participants) {
            List<RummikubTile> hand = new java.util.ArrayList<>();
            for (int i = 0; i < 14; i++) {
                hand.add(totalPool.remove(0));
            }
            
            RummikubPlayer player = RummikubPlayer.builder()
                    .game(game)
                    .nickname(nickname)
                    .handTiles(serialize(hand))
                    .hasMelded(false)
                    .build();
            game.getPlayers().add(player);
        }

        // 남은 타일 풀 저장
        game.setTilePool(serialize(totalPool));
        
        RummikubGame savedGame = gameRepository.save(game);
        
        // 타이머 시작
        startTurnTimer(room.getId(), savedGame);
        
        return savedGame.getId();
    }

    /**
     * 턴 시작 시 호출 (Timer 시작과 함께)
     */
    private void startTurnTimer(Long roomId, RummikubGame game) {
        // 1. 턴 시작 시점의 바닥 상태를 Redis에 스냅샷으로 저장 (복구용)
        String tableJson = serialize(game.getTableSets().stream()
                .map(set -> deserializeTiles(set.getTiles()))
                .toList());
        redisTemplate.opsForValue().set(SNAPSHOT_KEY + roomId, tableJson, 5, TimeUnit.MINUTES);
        
        // 2. 타이머 설정
        redisTemplate.opsForValue().set(TIMER_KEY + roomId, "running", 60, TimeUnit.SECONDS);
    }

    /**
     * 1. 조합 제출 (Turn Submit)
     */
    @Transactional
    public void submitTurn(Long roomId, RummikubSubmitRequest request) {
        RummikubGame game = gameRepository.findGameDetail(roomId).orElseThrow();
        
        // [보안] 1. 타일 총량 무결성 검사
        validateTileIntegrity(game, request);

        // 2. 바닥 조합 유효성 검사
        if (!validator.validateTable(request.getNewTable())) {
            throw new GameException(GameErrorCode.INVALID_COMBINATION);
        }

        RummikubPlayer player = playerRepository.findByGameIdAndNickname(roomId, request.getNickname()).orElseThrow();

        // 3. 첫 등록(30점) 규칙 체크
        if (!player.isHasMelded()) {
            if (!checkInitialMeld(game, request.getNewTable())) {
                throw new GameException(GameErrorCode.INSUFFICIENT_SCORE);
            }
            player.setHasMelded(true);
        }

        // 상태 업데이트 및 스냅샷 삭제
        updateTableSets(game, request.getNewTable());
        player.setHandTiles(serialize(request.getNewHand()));
        
        redisTemplate.delete(SNAPSHOT_KEY + roomId);

        if (request.getNewHand().isEmpty()) {
            processGameEnd(game, player);
        } else {
            // [LOG] 타일 제출 로그 기록
            saveRummikubLog(game, player.getNickname(), LogAction.TURN_SUBMIT, null, null, "Submitted!");
            completeTurn(game, RummikubEvent.EventType.TURN_CHANGED, request.getNickname());
        }
    }

    /**
     * 2. 타일 드로우 (Draw Tile)
     */
    @Transactional
    public void drawTile(Long roomId, String nickname) {
        RummikubGame game = gameRepository.findGameDetail(roomId)
                .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND));

        if (!game.getCurrentTurnNickname().equals(nickname)) {
            throw new GameException(GameErrorCode.NOT_YOUR_TURN);
        }

        List<RummikubTile> pool = deserializeTiles(game.getTilePool());
        if (pool.isEmpty()) throw new GameException(GameErrorCode.NO_MORE_TILES);

        RummikubTile drawn = pool.remove(0);
        RummikubPlayer player = playerRepository.findByGameIdAndNickname(roomId, nickname).orElseThrow();
        
        List<RummikubTile> hand = deserializeTiles(player.getHandTiles());
        hand.add(drawn);

        game.setTilePool(serialize(pool));
        player.setHandTiles(serialize(hand));

        // [LOG] 타일 드로우 로그 기록
        saveRummikubLog(game, nickname, LogAction.TILE_DRAW, drawn.getId(), null, "Drawn from pool");

        completeTurn(game, RummikubEvent.EventType.TURN_CHANGED, nickname);
    }

    /**
     * 3. 실시간 타일 이동 동기화용 (새로 추가)
     * 프론트에서 유효한 이동이 발생할 때마다 호출됨
     */
    @Transactional
    public void recordTileMove(Long roomId, String nickname, RummikubMoveRequest move) {
        // [LOG] 이동 로그 저장 및 브로드캐스팅
        RummikubGameLog log = RummikubGameLog.ofMove(
            roomId, nickname, move.getTileId(), 
            move.getFromX(), move.getFromY(), move.getToX(), move.getToY()
        );
        logRepository.save(log);

        // 실시간 동기화를 위해 다른 플레이어들에게 로그 전달
        messagingTemplate.convertAndSend("/topic/game/RUMMIKUB/" + roomId + "/sync", 
            RummikubGameLogResponse.from(log));
    }

    /**
     * 4. 타임아웃 처리 - 복구 로직 포함
     */
    @Transactional
    public void handleTimeout(Long roomId) {
        RummikubGame game = gameRepository.findGameDetail(roomId).orElseThrow();
        if (game.getStatus() == GameStatus.FINISHED) return;

        // [복구] 엉망이 된 바닥을 턴 시작 전 상태로 되돌림
        String snapshot = (String) redisTemplate.opsForValue().get(SNAPSHOT_KEY + roomId);
        if (snapshot != null) {
            List<List<RummikubTile>> originalTable = deserializeTable(snapshot);
            updateTableSets(game, originalTable);
        }

        // 페널티: 강제 드로우 및 턴 전환
        drawTile(roomId, game.getCurrentTurnNickname());
    }

    // --- 내부 헬퍼 메서드 ---

    private void completeTurn(RummikubGame game, RummikubEvent.EventType type, String sender) {
        passTurn(game);
        startTurnTimer(game.getId(), game);
        broadcastGameState(game, type, sender);
    }

    private void passTurn(RummikubGame game) {
        List<String> players = game.getPlayers().stream().map(RummikubPlayer::getNickname).toList();
        int nextIdx = (players.indexOf(game.getCurrentTurnNickname()) + 1) % players.size();
        game.setCurrentTurnNickname(players.get(nextIdx));
    }

    private boolean checkInitialMeld(RummikubGame game, List<List<RummikubTile>> newTable) {
        // 1. 기존 바닥(Table)에 깔려있던 모든 타일의 ID를 수집
        Set<Integer> oldTileIds = game.getTableSets().stream()
                .flatMap(set -> deserializeTiles(set.getTiles()).stream())
                .map(RummikubTile::getId)
                .collect(Collectors.toSet());

        int pureNewSetScore = 0;

        for (List<RummikubTile> set : newTable) {
            // 2. 이 세트가 기존 바닥 타일을 하나라도 포함하고 있는지 확인
            boolean isInteractingWithTable = set.stream()
                    .anyMatch(tile -> oldTileIds.contains(tile.getId()));

            // 3. 바닥 타일이 섞이지 않은 '순수하게 손패로만 만든 세트'인 경우에만 점수 합산
            if (!isInteractingWithTable) {
                // Validator를 통해 해당 세트의 유효성 검사 및 점수 계산
                if (validator.isValidSet(set)) {
                    pureNewSetScore += validator.calculateMeldScore(List.of(set));
                }
            }
        }

        // 4. 순수 새 세트들의 합이 30점 이상이어야 함
        return pureNewSetScore >= 30;
    }

    private void updateTableSets(RummikubGame game, List<List<RummikubTile>> newTable) {
        game.getTableSets().clear();
        for (int i = 0; i < newTable.size(); i++) {
            game.getTableSets().add(RummikubTableSet.builder()
                    .game(game)
                    .tiles(serialize(newTable.get(i)))
                    .setOrder(i)
                    .build());
        }
    }

    @Transactional
    protected void processGameEnd(RummikubGame game, RummikubPlayer winnerPlayer) {
        game.setStatus(GameStatus.FINISHED);
        
        List<User> participants = game.getPlayers().stream()
                .map(p -> userRepository.findByNickname(p.getNickname()).orElseThrow())
                .toList();
        User winner = userRepository.findByNickname(winnerPlayer.getNickname()).orElse(null);

        // 공통 엔진 호출 (MMR, 경험치 등)
        gameService.processCommonGameEnd(GameType.RUMMIKUB, participants, winner);
        
        // 게임 전적 기록
        Map<String, Object> details = new HashMap<>();
        List<RummikubPlayerScoreDto> scores = game.getPlayers().stream()
            .map(p -> {
                // 벌점 계산 (조커 30점, 나머지는 숫자 합)
                int penalty = deserializeTiles(p.getHandTiles()).stream()
                    .mapToInt(t -> t.isJoker() ? 30 : t.getNumber())
                    .sum();
                
                return RummikubPlayerScoreDto.builder()
                    .nickname(p.getNickname())
                    .score(penalty)
                    .build();
            }).toList();

        // 기록용 데이터 구성 (예: {"scores": [{"nickname": "옹옹", "score": 15}, ...]})
        details.put("playerScores", scores);
        details.put("totalPenaltyPool", scores.stream().mapToInt(RummikubPlayerScoreDto::getScore).sum());

        gameHistoryService.recordGame(
            game.getId(),
            GameType.RUMMIKUB,
            participants.stream().map(User::getId).toList(),
            winner != null ? winner.getId() : null,
            details
        );

        // 2. [핵심] GameRoom 상태 초기화
        GameRoom room = gameRoomRepository.findById(game.getId()).orElse(null);
        if (room != null) {
            room.backToWaiting(); // status = WAITING, currentGameId = null
            gameRoomRepository.save(room);

            // 유저 위치 정보 복구 및 준비 상태 초기화
            String readyKey = String.format("room:%d:ready", room.getId());
            for (RummikubPlayer player : game.getPlayers()) {
                String nickname = player.getNickname();
                redisTemplate.opsForValue().set("user_at_room:" + nickname, String.valueOf(room.getId()), 24, TimeUnit.HOURS);
                redisTemplate.opsForHash().put(readyKey, nickname, "false");
            }
        }
        
        redisTemplate.delete(TIMER_KEY + game.getId());
        
        messagingTemplate.convertAndSend("/topic/game/RUMMIKUB/" + game.getId(), RummikubEvent.builder()
                .type(RummikubEvent.EventType.GAME_OVER)
                .sender("SYSTEM")
                .data(getFinalResult(game))
                .build());
    }

    private RummikubResultResponse getFinalResult(RummikubGame game) {
        List<RummikubPlayerScoreDto> finalScores = game.getPlayers().stream()
            .map(p -> RummikubPlayerScoreDto.builder()
                .nickname(p.getNickname())
                .score(deserializeTiles(p.getHandTiles()).stream()
                    .mapToInt(t -> t.isJoker() ? 30 : t.getNumber()).sum())
                .isWinner(p.getNickname().equals(game.getCurrentTurnNickname()))
                .build())
            .toList();

        return RummikubResultResponse.builder()
                .winnerNickname(game.getCurrentTurnNickname())
                .finalScores(finalScores)
                .build();
    }

    private void broadcastGameState(RummikubGame game, RummikubEvent.EventType type, String sender) {
        Long ttl = redisTemplate.getExpire(TIMER_KEY + game.getId(), TimeUnit.SECONDS);
        
        RummikubEvent event = RummikubEvent.builder()
                .type(type)
                .sender(sender)
                .nextTurn(game.getCurrentTurnNickname())
                .remainingSeconds(ttl != null && ttl > 0 ? ttl : 0)
                .build();

        messagingTemplate.convertAndSend("/topic/game/RUMMIKUB/" + game.getId(), event);
    }

    private String serialize(Object obj) {
        try { return objectMapper.writeValueAsString(obj); }
        catch (Exception e) { throw new RuntimeException("Serialization Error", e); }
    }

    public List<RummikubTile> deserializeTiles(String json) {
        try { return objectMapper.readValue(json, new TypeReference<List<RummikubTile>>() {}); }
        catch (Exception e) { throw new RuntimeException("Deserialization Error", e); }
    }

    // --- 로그 저장 헬퍼 메서드 ---
    private void saveRummikubLog(RummikubGame game, String nickname, LogAction action, Integer tileId, List<Integer> tileIds, String memo) {
        RummikubGameLog log = RummikubGameLog.builder()
                .gameId(game.getId())
                .gameType(GameType.RUMMIKUB)
                .nickname(nickname)
                .action(action)
                .tileId(tileId)
                .tileIds(tileIds)
                .memo(memo)
                .timestamp(LocalDateTime.now())
                .build();
        logRepository.save(log);
    }

    /**
     * 게임 상태 동기화 데이터 조회 (새로고침/재접속 대응)
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getGameSyncData(Long roomId) {
        RummikubGame game = gameRepository.findGameDetail(roomId)
                .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND));

        Map<String, Object> syncData = new HashMap<>();
        
        // 1. 바닥 타일 상태
        List<List<RummikubTile>> table = game.getTableSets().stream()
                .map(set -> deserializeTiles(set.getTiles()))
                .toList();

        // 2. 플레이어별 정보 (손패 개수, 등록 여부 등)
        List<Map<String, Object>> playersInfo = game.getPlayers().stream().map(p -> {
            Map<String, Object> pMap = new HashMap<>();
            // ✅ add() 대신 put() 사용
            pMap.put("nickname", p.getNickname());
            pMap.put("handCount", deserializeTiles(p.getHandTiles()).size());
            pMap.put("isHasMelded", p.isHasMelded());
            return pMap;
        }).toList();

        // 3. 전체 데이터 put
        syncData.put("table", table);
        syncData.put("players", playersInfo);
        syncData.put("currentTurn", game.getCurrentTurnNickname());
        syncData.put("status", game.getStatus());
        
        // 타일 더미 남은 개수
        List<RummikubTile> pool = deserializeTiles(game.getTilePool());
        syncData.put("tilePoolCount", pool.size());

        return syncData;
    }

    private void validateTileIntegrity(RummikubGame game, RummikubSubmitRequest request) {
        // 기존 바닥 타일 ID + 플레이어의 기존 손패 타일 ID
        Set<Integer> beforeIds = new HashSet<>();
        game.getTableSets().forEach(set -> 
            deserializeTiles(set.getTiles()).forEach(t -> beforeIds.add(t.getId())));
        
        RummikubPlayer player = playerRepository.findByGameIdAndNickname(game.getId(), request.getNickname()).orElseThrow();
        deserializeTiles(player.getHandTiles()).forEach(t -> beforeIds.add(t.getId()));

        // 제출 후 바닥 타일 ID + 제출 후 손패 타일 ID
        Set<Integer> afterIds = new HashSet<>();
        request.getNewTable().forEach(set -> set.forEach(t -> afterIds.add(t.getId())));
        request.getNewHand().forEach(t -> afterIds.add(t.getId()));

        // 두 ID 집합이 정확히 일치해야 함 (타일 증발/복사 방지)
        if (!beforeIds.equals(afterIds)) {
            throw new GameException(GameErrorCode.BAD_REQUEST, "타일 데이터 부정 조작이 감지되었습니다.");
        }
    }

    private List<List<RummikubTile>> deserializeTable(String json) {
        try { return objectMapper.readValue(json, new TypeReference<>() {}); }
        catch (Exception e) { throw new RuntimeException(e); }
    }
}