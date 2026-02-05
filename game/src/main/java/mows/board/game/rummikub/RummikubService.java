package mows.board.game.rummikub;

import java.util.List;
import java.util.concurrent.TimeUnit;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import mows.board.game.entity.User;
import mows.board.game.exception.GameException;
import mows.board.game.repository.UserRepository;
import mows.board.game.service.GameService;
import mows.board.game.type.GameErrorCode;
import mows.board.game.type.GameStatus;
import mows.board.game.type.GameType;
import mows.board.game.util.RummikubCalculator;

@Service
@RequiredArgsConstructor
public class RummikubService {

    private final RummikubGameRepository gameRepository;
    private final RummikubPlayerRepository playerRepository;
    private final UserRepository userRepository;
    private final RummikubValidator validator;
    private final GameService gameService;
    private final RedisTemplate<String, Object> redisTemplate;
    private final SimpMessagingTemplate messagingTemplate;
    private final ObjectMapper objectMapper;

    private static final String TIMER_KEY = "rummikub:timer:";

    /**
     * 1. 조합 제출 (Turn Submit)
     */
    @Transactional
    public void submitTurn(Long roomId, RummikubSubmitRequest request) {
        RummikubGame game = gameRepository.findGameDetail(roomId)
                .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND));

        // 턴 권한 확인
        if (!game.getCurrentTurnNickname().equals(request.getNickname())) {
            throw new GameException(GameErrorCode.NOT_YOUR_TURN);
        }

        // 바닥 조합 유효성 검사
        if (!validator.validateTable(request.getNewTable())) {
            throw new GameException(GameErrorCode.INVALID_COMBINATION);
        }

        RummikubPlayer player = playerRepository.findByGameRoomIdAndNickname(roomId, request.getNickname())
                .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND));

        // 첫 등록(30점) 규칙 체크
        if (!player.isHasMelded()) {
            if (!checkInitialMeld(game, request.getNewTable())) {
                throw new GameException(GameErrorCode.INSUFFICIENT_SCORE);
            }
            player.setHasMelded(true);
        }

        // 상태 업데이트
        updateTableSets(game, request.getNewTable());
        player.setHandTiles(serialize(request.getNewHand()));

        // 종료 여부 확인 및 후속 처리
        if (request.getNewHand().isEmpty()) {
            processGameEnd(game, player);
        } else {
            completeTurn(game, roomId, RummikubEvent.EventType.TURN_SUBMITTED, request.getNickname());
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
        RummikubPlayer player = playerRepository.findByGameRoomIdAndNickname(roomId, nickname).orElseThrow();
        
        List<RummikubTile> hand = deserializeTiles(player.getHandTiles());
        hand.add(drawn);

        game.setTilePool(serialize(pool));
        player.setHandTiles(serialize(hand));

        completeTurn(game, roomId, RummikubEvent.EventType.TILE_DRAWN, nickname);
    }

    /**
     * 3. 타임아웃 처리
     */
    @Transactional
    public void handleTimeout(Long roomId) {
        RummikubGame game = gameRepository.findGameDetail(roomId).orElseThrow();
        if (game.getStatus() == GameStatus.FINISHED) return;

        // 페널티: 강제 드로우 및 턴 전환
        drawTile(roomId, game.getCurrentTurnNickname());
        broadcastGameState(game, RummikubEvent.EventType.TURN_CHANGED, "SYSTEM");
    }

    // --- 내부 헬퍼 메서드 ---

    private void completeTurn(RummikubGame game, Long roomId, RummikubEvent.EventType type, String sender) {
        passTurn(game);
        startTurnTimer(roomId);
        broadcastGameState(game, type, sender);
    }

    private void passTurn(RummikubGame game) {
        List<String> players = game.getPlayers().stream().map(RummikubPlayer::getNickname).toList();
        int nextIdx = (players.indexOf(game.getCurrentTurnNickname()) + 1) % players.size();
        game.setCurrentTurnNickname(players.get(nextIdx));
    }

    private boolean checkInitialMeld(RummikubGame game, List<List<RummikubTile>> newTable) {
        int newSetsScore = 0;
        List<String> oldSetsJson = game.getTableSets().stream()
                .map(RummikubTableSet::getTiles)
                .toList();

        for (List<RummikubTile> set : newTable) {
            if (!oldSetsJson.contains(serialize(set))) {
                newSetsScore += RummikubCalculator.calculateSetScore(set);
            }
        }
        return newSetsScore >= 30;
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
        
        redisTemplate.delete(TIMER_KEY + game.getRoomId());
        
        messagingTemplate.convertAndSend("/topic/game/" + game.getRoomId(), RummikubEvent.builder()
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
        Long ttl = redisTemplate.getExpire(TIMER_KEY + game.getRoomId(), TimeUnit.SECONDS);
        
        RummikubEvent event = RummikubEvent.builder()
                .type(type)
                .sender(sender)
                .nextTurn(game.getCurrentTurnNickname())
                .remainingSeconds(ttl != null && ttl > 0 ? ttl : 0)
                .build();

        messagingTemplate.convertAndSend("/topic/game/" + game.getRoomId(), event);
    }

    private void startTurnTimer(Long roomId) {
        redisTemplate.opsForValue().set(TIMER_KEY + roomId, "running", 60, TimeUnit.SECONDS);
    }

    private String serialize(Object obj) {
        try { return objectMapper.writeValueAsString(obj); }
        catch (Exception e) { throw new RuntimeException("Serialization Error", e); }
    }

    private List<RummikubTile> deserializeTiles(String json) {
        try { return objectMapper.readValue(json, new TypeReference<List<RummikubTile>>() {}); }
        catch (Exception e) { throw new RuntimeException("Deserialization Error", e); }
    }
}