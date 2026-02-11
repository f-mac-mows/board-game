package mows.board.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.transaction.annotation.Transactional;

import mows.board.game.entity.GameRoom;
import mows.board.game.entity.User;
import mows.board.game.entity.UserAccountStat;
import mows.board.game.entity.UserStat;
import mows.board.game.exception.GameException;
import mows.board.game.repository.GameRoomRepository;
import mows.board.game.repository.UserAccountStatRepository;
import mows.board.game.repository.UserRepository;
import mows.board.game.repository.UserStatRepository;
import mows.board.game.rummikub.RummikubBoardTileRequest;
import mows.board.game.rummikub.RummikubService;
import mows.board.game.rummikub.RummikubSubmitRequest;
import mows.board.game.rummikub.RummikubTile;
import mows.board.game.rummikub.TileColor;
import mows.board.game.rummikub.entity.RummikubBoardTile;
import mows.board.game.rummikub.entity.RummikubGame;
import mows.board.game.rummikub.entity.RummikubPlayer;
import mows.board.game.rummikub.repository.RummikubBoardTileRepository;
import mows.board.game.rummikub.repository.RummikubGameRepository;
import mows.board.game.rummikub.repository.RummikubPlayerRepository;
import mows.board.game.type.GameStatus;
import mows.board.game.type.GameType;
import mows.board.game.util.RummikubCalculator;

@SpringBootTest
@Transactional
public class RummikubServiceIntegrationTest {

    @Autowired private RummikubService rummikubService;
    @Autowired private GameRoomRepository gameRoomRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private UserStatRepository userStatRepository;
    @Autowired private UserAccountStatRepository userAccountStatRepository;
    @Autowired private RummikubGameRepository gameRepository;
    @Autowired private RummikubPlayerRepository playerRepository;
    @Autowired private RummikubBoardTileRepository boardTileRepository;
    @Autowired private RedisTemplate<String, Object> redisTemplate;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private jakarta.persistence.EntityManager em; // 1. EntityManager 주입 추가


    private final String PLAYER_ONG = "옹옹";
    private final String PLAYER_WAL = "왈렁위";

    @BeforeEach
    void setUp() {
        User u1 = ensureUserExists(PLAYER_ONG, "ong@test.com");
        User u2 = ensureUserExists(PLAYER_WAL, "wal@test.com");

        ensureUserStatExists(u1);
        ensureUserStatExists(u2);

        ensureUserAccountStatExists(u1);
        ensureUserAccountStatExists(u2);

        // 영속성 컨텍스트 초기화로 DB와 상태 동기화
        em.flush();
        em.clear();
    }

    /**
     * 핵심: 모든 테스트 시나리오의 기반이 되는 고정 환경 설정
     * - WAL Hand: RED 10,11,12 (ID 10,11,12) / BLUE 1,2,3 (ID 14,15,16) / BLACK 4 (ID 43)
     * - ONG Hand: RED 1,2,3 (ID 1,2,3)
     * - Board: BLACK 1,2,3 (ID 40,41,42)
     */
    private void setupBaseScenario(Long roomId, Long gameId) {
        // 1. 모든 타일 106장 생성 및 ID순 정렬 (ID 1 ~ 106)
        List<RummikubTile> allTiles = RummikubCalculator.generateInitialTiles();
        allTiles.sort(Comparator.comparingInt(RummikubTile::getId));

        // 2. 고정 위치 할당
        List<Integer> walIds = List.of(10, 11, 12, 14, 15, 16, 43); 
        List<Integer> ongIds = List.of(1, 2, 3);
        List<Integer> boardIds = List.of(40, 41, 42);

        // 3. DB 강제 주입: 바닥 타일
        boardTileRepository.deleteByGameId(gameId);
        saveBoardTile(gameId, 40, "BLACK_1", 100, 100, 1L);
        saveBoardTile(gameId, 41, "BLACK_2", 160, 100, 1L);
        saveBoardTile(gameId, 42, "BLACK_3", 220, 100, 1L);

        // 4. DB 강제 주입: 플레이어 핸드
        updatePlayerTiles(gameId, PLAYER_WAL, filterByIds(allTiles, walIds), false);
        updatePlayerTiles(gameId, PLAYER_ONG, filterByIds(allTiles, ongIds), false);

        // 5. DB 강제 주입: 나머지 타일 Pool (무결성 통과를 위해 남은 타일 93장 전부)
        Set<Integer> usedIds = new HashSet<>();
        usedIds.addAll(walIds); usedIds.addAll(ongIds); usedIds.addAll(boardIds);

        List<RummikubTile> pool = allTiles.stream()
                .filter(t -> !usedIds.contains(t.getId())).toList();

        RummikubGame game = gameRepository.findById(gameId).orElseThrow();
        game.setTilePool(serialize(pool));
        game.setCurrentTurnNickname(PLAYER_WAL);
        gameRepository.saveAndFlush(game);

        // 6. Redis 스냅샷 동기화
        syncRedisSnapshot(roomId, gameId);
    }

    // --- 헬퍼 메서드 (중복 제거 및 가독성 최적화) ---

    private List<RummikubTile> filterByIds(List<RummikubTile> all, List<Integer> ids) {
        return all.stream().filter(t -> ids.contains(t.getId())).toList();
    }

    private void updatePlayerTiles(Long gameId, String nickname, List<RummikubTile> tiles, boolean hasMelded) {
        RummikubPlayer p = playerRepository.findByGameIdAndNickname(gameId, nickname).orElseThrow();
        p.setHandTiles(serialize(tiles));
        p.setHasMelded(hasMelded);
        playerRepository.saveAndFlush(p);
    }

    private void saveBoardTile(Long gameId, int tileId, String val, double x, double y, Long setId) {
        RummikubGame game = gameRepository.getReferenceById(gameId);
        boardTileRepository.save(RummikubBoardTile.builder()
                .game(game).tileId(tileId).tileValue(val).x(x).y(y).setId(setId).build());
    }

    private String serialize(Object obj) {
        try { return objectMapper.writeValueAsString(obj); }
        catch (Exception e) { throw new RuntimeException(e); }
    }

    private void syncRedisSnapshot(Long roomId, Long gameId) {
        List<RummikubBoardTileRequest> board = getCurrentBoardRequests(gameId);
        redisTemplate.opsForValue().set("rummikub:snapshot:" + roomId, serialize(board));
    }

    private List<RummikubBoardTileRequest> getCurrentBoardRequests(Long gameId) {
        return boardTileRepository.findByGameId(gameId).stream()
                .map(t -> createTileRequest(t.getTileId(), t.getTileValue(), t.getX(), t.getY(), t.getSetId()))
                .collect(Collectors.toList());
    }

    private RummikubBoardTileRequest createTileRequest(int id, String val, double x, double y, Long setId) {
        RummikubBoardTileRequest req = new RummikubBoardTileRequest();
        req.setTileId(id); req.setTileValue(val); req.setX(x); req.setY(y); req.setSetId(setId);
        return req;
    }

    private GameRoom createRealRoom() {
        return gameRoomRepository.save(GameRoom.builder()
                .title("테스트방").hostNickname(PLAYER_WAL).gameType(GameType.RUMMIKUB)
                .maxPlayers(4).status(GameStatus.WAITING).currentPlayers(2).build());
    }

    private User ensureUserExists(String nickname, String email) {
        return userRepository.findByNickname(nickname)
                .orElseGet(() -> userRepository.save(User.builder().nickname(nickname).email(email).password("testpassword").build()));
    }

    private void ensureUserAccountStatExists(User user) {
        if (!userAccountStatRepository.existsByUser(user)) {
            userAccountStatRepository.save(UserAccountStat.builder()
                    .user(user)
                    .build()); // 빌더 내부에서 기본값(level 1, exp 0 등) 세팅됨
        }
    }

    private void ensureUserStatExists(User user) {
        if (userStatRepository.findByUserAndGameType(user, GameType.RUMMIKUB).isEmpty()) {
            userStatRepository.save(UserStat.builder().user(user).gameType(GameType.RUMMIKUB).mmr(1000).build());
        }
    }

    private void updatePlayerMeldStatus(Long gameId, String nickname, boolean hasMelded) {
        RummikubPlayer p = playerRepository.findByGameIdAndNickname(gameId, nickname).orElseThrow();
        p.setHasMelded(hasMelded);
        playerRepository.saveAndFlush(p);
    }

    @Test
    @DisplayName("1. 미등록 유저(hasMelded=false)가 기존 바닥 타일을 이용하면 실패한다")
    void submitTurn_InitialMeld_UsingBoardTile_Fail() {
        // Given
        GameRoom room = createRealRoom();
        Long gameId = rummikubService.startGame(room, List.of(PLAYER_WAL, PLAYER_ONG));
        setupBaseScenario(room.getId(), gameId); // WAL: hasMelded=false

        List<RummikubBoardTileRequest> board = getCurrentBoardRequests(gameId);
        List<RummikubTile> currentHand = rummikubService.getPlayerHand(room.getId(), PLAYER_WAL);

        // 행동: 바닥의 BLACK 1,2,3(setId: 1L) 중 하나를 이동시키거나 거기에 붙임
        // 여기서는 바닥 타일 40번에 내 손패 10번을 붙이려는 시도
        board.add(createTileRequest(10, "RED_10", 300, 300, 1L)); 

        RummikubSubmitRequest request = RummikubSubmitRequest.builder()
                .nickname(PLAYER_WAL).boardTiles(board)
                .newHand(currentHand.stream().filter(t -> t.getId() != 10).toList())
                .build();

        // Then: 등록 전에는 바닥 타일 조작 불가 에러 발생
        assertThatThrownBy(() -> rummikubService.submitTurn(room.getId(), request))
                .isInstanceOf(GameException.class)
                .hasMessageContaining("조합"); 
    }

    @Test
    @DisplayName("2. 미등록 유저가 30점 미만으로 신규 세트를 제출하면 실패한다")
    void submitTurn_InitialMeld_LowScore_Fail() {
        GameRoom room = createRealRoom();
        Long gameId = rummikubService.startGame(room, List.of(PLAYER_WAL, PLAYER_ONG));
        setupBaseScenario(room.getId(), gameId);

        List<RummikubBoardTileRequest> board = getCurrentBoardRequests(gameId);
        List<Integer> placingIds = List.of(14, 15, 16); // BLUE 1, 2, 3 (6점)
        
        board.add(createTileRequest(14, "BLUE_1", 400, 400, 2L));
        board.add(createTileRequest(15, "BLUE_2", 460, 400, 2L));
        board.add(createTileRequest(16, "BLUE_3", 520, 400, 2L));

        // 🔥 핵심: 서버에서 현재 WAL의 손패를 직접 가져온 뒤 필터링 (무결성 통과 비결)
        List<RummikubTile> serverHand = rummikubService.getPlayerHand(room.getId(), PLAYER_WAL);
        List<RummikubTile> newHand = serverHand.stream()
                .filter(t -> !placingIds.contains(t.getId()))
                .collect(Collectors.toList());

        RummikubSubmitRequest request = RummikubSubmitRequest.builder()
                .nickname(PLAYER_WAL).boardTiles(board).newHand(newHand).build();

        assertThatThrownBy(() -> rummikubService.submitTurn(room.getId(), request))
                .isInstanceOf(GameException.class)
                .hasMessageContaining("30점");
    }

    @Test
    @DisplayName("3. 미등록 유저가 30점 이상 제출하면 성공하고 턴이 변경된다")
    void submitTurn_InitialMeld_Success_And_TurnChange() {
        GameRoom room = createRealRoom();
        Long gameId = rummikubService.startGame(room, List.of(PLAYER_WAL, PLAYER_ONG));
        setupBaseScenario(room.getId(), gameId);

        List<RummikubBoardTileRequest> board = getCurrentBoardRequests(gameId);
        List<Integer> placingIds = List.of(10, 11, 12); // RED 10, 11, 12 (33점)
        
        board.add(createTileRequest(10, "RED_10", 400, 500, 2L));
        board.add(createTileRequest(11, "RED_11", 460, 500, 2L));
        board.add(createTileRequest(12, "RED_12", 520, 500, 2L));

        List<RummikubTile> serverHand = rummikubService.getPlayerHand(room.getId(), PLAYER_WAL);
        List<RummikubTile> newHand = serverHand.stream()
                .filter(t -> !placingIds.contains(t.getId()))
                .collect(Collectors.toList());

        RummikubSubmitRequest request = RummikubSubmitRequest.builder()
                .nickname(PLAYER_WAL).boardTiles(board).newHand(newHand).build();

        assertDoesNotThrow(() -> rummikubService.submitTurn(room.getId(), request));

        RummikubGame game = gameRepository.findById(gameId).get();
        assertThat(game.getCurrentTurnNickname()).isEqualTo(PLAYER_ONG);
    }

    @Test
    @DisplayName("4. 기등록 유저(hasMelded=true)는 바닥 타일을 재조합하여 제출할 수 있다")
    void submitTurn_Recombine_Board_Success() {
        GameRoom room = createRealRoom();
        Long gameId = rummikubService.startGame(room, List.of(PLAYER_WAL, PLAYER_ONG));
        setupBaseScenario(room.getId(), gameId);
        
        // WAL을 등록 상태로 변경 (setupBaseScenario에 이미 walIds에 43번 포함됨)
        updatePlayerMeldStatus(gameId, PLAYER_WAL, true);

        List<RummikubBoardTileRequest> board = getCurrentBoardRequests(gameId);
        // 바닥의 BLACK 1,2,3(1L)에 BLACK 4(ID:43)를 붙임
        board.add(createTileRequest(43, "BLACK_4", 280, 100, 1L)); 

        List<RummikubTile> serverHand = rummikubService.getPlayerHand(room.getId(), PLAYER_WAL);
        List<RummikubTile> newHand = serverHand.stream()
                .filter(t -> t.getId() != 43)
                .collect(Collectors.toList());

        RummikubSubmitRequest request = RummikubSubmitRequest.builder()
                .nickname(PLAYER_WAL).boardTiles(board).newHand(newHand).build();

        // 족보 완성 + 기등록 상태이므로 성공해야 함
        assertDoesNotThrow(() -> rummikubService.submitTurn(room.getId(), request));
    }

    @Test
    @DisplayName("5. 제출 실패 시 Redis 스냅샷을 통해 바닥 타일이 복구되어야 한다")
    void submitTurn_Fail_And_Snapshot_Recovery() {
        // Given
        GameRoom room = createRealRoom();
        Long gameId = rummikubService.startGame(room, List.of(PLAYER_WAL, PLAYER_ONG));
        setupBaseScenario(room.getId(), gameId); // 초기 스냅샷: BLACK 1,2,3

        // 유효하지 않은 요청 (30점 미만 제출 시도)
        List<RummikubBoardTileRequest> invalidBoard = new ArrayList<>(); 
        invalidBoard.add(createTileRequest(10, "RED_10", 0, 0, 99L));

        RummikubSubmitRequest request = RummikubSubmitRequest.builder()
                .nickname(PLAYER_WAL).boardTiles(invalidBoard).newHand(List.of()).build();

        // When
        try { rummikubService.submitTurn(room.getId(), request); } catch (Exception ignored) {}

        // Then: DB의 바닥 타일이 초기 스냅샷(BLACK 1,2,3) 상태와 일치하는지 확인
        List<RummikubBoardTile> recoveredTiles = boardTileRepository.findByGameId(gameId);
        assertThat(recoveredTiles).hasSize(3);
        assertThat(recoveredTiles.stream().map(RummikubBoardTile::getTileId))
                .containsExactlyInAnyOrder(40, 41, 42);
    }

    @Test
    @DisplayName("6. 조커를 포함하여 30점 이상 제출하면 성공한다")
    void submitTurn_WithJoker_InitialMeld_Success() {
        GameRoom room = createRealRoom();
        Long gameId = rummikubService.startGame(room, List.of(PLAYER_WAL, PLAYER_ONG));
        setupBaseScenario(room.getId(), gameId);

        List<RummikubTile> serverHand = rummikubService.getPlayerHand(room.getId(), PLAYER_WAL);
        List<RummikubTile> newHandWithJoker = new ArrayList<>(serverHand);
        
        // 🧩 엔티티 구조 반영: color는 JOKER, number는 0
        RummikubTile joker = RummikubTile.builder()
                .id(105)
                .number(0)
                .color(TileColor.JOKER)
                .build();
        newHandWithJoker.add(joker);
        
        // WAL의 핸드 강제 업데이트
        updatePlayerTiles(gameId, PLAYER_WAL, newHandWithJoker, false);

        List<RummikubBoardTileRequest> board = getCurrentBoardRequests(gameId);
        // RED 10, 11 + 조커(12 역할 수행)
        board.add(createTileRequest(10, "RED_10", 700, 700, 3L));
        board.add(createTileRequest(11, "RED_11", 760, 700, 3L));
        board.add(createTileRequest(105, "JOKER_BLACK", 820, 700, 3L)); // 조커는 보드 위에서 변신한 값으로 요청

        List<RummikubTile> finalHand = newHandWithJoker.stream()
                .filter(t -> t.getId() != 10 && t.getId() != 11 && t.getId() != 105)
                .collect(Collectors.toList());

        RummikubSubmitRequest request = RummikubSubmitRequest.builder()
                .nickname(PLAYER_WAL).boardTiles(board).newHand(finalHand).build();

        // Then: 조커를 포함한 30점 이상(10+11+12=33) 등록 성공 검증
        assertDoesNotThrow(() -> rummikubService.submitTurn(room.getId(), request));
    }

    @Test
    @DisplayName("7. 마지막 타일을 제출하면 게임이 종료되고 MMR이 업데이트된다")
    void submitTurn_GameEnd_And_MMR_Update() {
        // Given
        GameRoom tempRoom = createRealRoom();
        Long gameId = rummikubService.startGame(tempRoom, List.of(PLAYER_WAL, PLAYER_ONG));
        Long roomId = tempRoom.getId();

        // 1. 여기까지의 영속성 상태를 완전히 DB에 반영하고 비웁니다.
        // 서비스 내부에서 '새로운 마음으로' DB 조회를 하게 만들기 위함입니다.
        em.flush();
        em.clear();

        // 2. 시나리오 셋업 (roomId와 gameId만 사용하여 데이터 준비)
        setupBaseScenario(roomId, gameId);
        
        // WAL의 상태 업데이트 (등록 완료 상태 + 타일 1장만 남김)
        updatePlayerTiles(gameId, PLAYER_WAL, filterByIds(RummikubCalculator.generateInitialTiles(), List.of(43)), true);
        
        // MMR 비교를 위한 사전 조회
        User user = userRepository.findByNickname(PLAYER_WAL).get();
        int initialMmr = userStatRepository.findByUserAndGameType(user, GameType.RUMMIKUB).get().getMmr();

        // 제출 요청 준비
        List<RummikubBoardTileRequest> board = getCurrentBoardRequests(gameId);
        board.add(createTileRequest(43, "BLACK_4", 280, 100, 1L)); 
        RummikubSubmitRequest request = RummikubSubmitRequest.builder()
                .nickname(PLAYER_WAL)
                .boardTiles(board)
                .newHand(List.of()) // 손패를 비움으로써 게임 종료 유도
                .build();

        // When
        // 서비스 내부의 findGameDetail이 이제 gameRoom을 Fetch Join으로 가져오므로
        // processGameEnd에서 room.backToWaiting()을 호출해도 'no session' 에러가 나지 않습니다!
        assertDoesNotThrow(() -> rummikubService.submitTurn(roomId, request));

        // Then
        em.flush();
        em.clear(); // 결과 확인을 위해 다시 세션 초기화

        // 방 상태가 WAITING으로 돌아왔는지 확인
        GameRoom updatedRoom = gameRoomRepository.findById(roomId).get();
        assertThat(updatedRoom.getStatus()).isEqualTo(GameStatus.WAITING);

        // MMR이 올랐는지 확인
        UserStat walStat = userStatRepository.findByUserAndGameType(user, GameType.RUMMIKUB).get();
        assertThat(walStat.getMmr()).isGreaterThan(initialMmr);

        User ongUser = userRepository.findByNickname(PLAYER_ONG).get();
        UserStat ongStat = userStatRepository.findByUserAndGameType(ongUser, GameType.RUMMIKUB).get();
        assertThat(ongStat.getMmr()).isLessThan(1000); // 초기 MMR 1000 기준

        Object userLocation = redisTemplate.opsForValue().get("user_at_room:" + PLAYER_WAL);
        assertThat(userLocation.toString()).isEqualTo(String.valueOf(roomId));

        String readyKey = "room:" + roomId + ":ready";
        Object walReady = redisTemplate.opsForHash().get(readyKey, PLAYER_WAL);
        Object ongReady = redisTemplate.opsForHash().get(readyKey, PLAYER_ONG);
        assertThat(walReady).isEqualTo("false");
        assertThat(ongReady).isEqualTo("false");
    }

    @Test
    @DisplayName("8-1. 아무 타일도 내지 않고 제출(submitTurn)하면 예외가 발생한다")
    void submitTurn_NoAction_Fail() {
        // Given
        GameRoom room = createRealRoom();
        Long gameId = rummikubService.startGame(room, List.of(PLAYER_WAL, PLAYER_ONG));
        setupBaseScenario(room.getId(), gameId);

        updatePlayerMeldStatus(gameId, PLAYER_WAL, true);

        // 현재 서버에 저장된 핸드 그대로 가져옴
        List<RummikubTile> initialHand = rummikubService.getPlayerHand(room.getId(), PLAYER_WAL);
        List<RummikubBoardTileRequest> board = getCurrentBoardRequests(gameId);

        // 조작 없이 핸드와 보드를 그대로 다시 제출
        RummikubSubmitRequest request = RummikubSubmitRequest.builder()
                .nickname(PLAYER_WAL)
                .boardTiles(board)
                .newHand(initialHand)
                .build();

        // When & Then: "타일을 최소 한 장 이상 내야 합니다" 에러 발생 확인
        assertThatThrownBy(() -> rummikubService.submitTurn(room.getId(), request))
                .isInstanceOf(GameException.class)
                .hasMessageContaining("최소 한 장 이상");
    }

    @Test
    @DisplayName("8-2. 낼 타일이 없어 타일을 뽑으면(drawTile) 핸드가 늘어나고 턴이 변경된다")
    void drawTile_Success_And_TurnChange() {
        // Given
        GameRoom room = createRealRoom();
        Long gameId = rummikubService.startGame(room, List.of(PLAYER_WAL, PLAYER_ONG));
        setupBaseScenario(room.getId(), gameId);

        int initialHandSize = rummikubService.getPlayerHand(room.getId(), PLAYER_WAL).size();
        
        RummikubGame initialGame = gameRepository.findById(gameId).get();
        int initialPoolSize = deserializeTiles(initialGame.getTilePool()).size();

        // When: 타일 뽑기 수행
        assertDoesNotThrow(() -> rummikubService.drawTile(room.getId(), PLAYER_WAL));

        // Then
        em.flush();
        em.clear();

        // 1. 핸드 타일이 1장 늘어났는가?
        List<RummikubTile> finalHand = rummikubService.getPlayerHand(room.getId(), PLAYER_WAL);
        assertThat(finalHand.size()).isEqualTo(initialHandSize + 1);

        // 2. 타일 풀에서 1장이 줄어들었는가?
        RummikubGame finalGame = gameRepository.findById(gameId).get();
        int finalPoolSize = deserializeTiles(finalGame.getTilePool()).size();
        assertThat(finalPoolSize).isEqualTo(initialPoolSize - 1);

        // 3. 턴이 상대방(PLAYER_ONG)으로 넘어갔는가?
        assertThat(finalGame.getCurrentTurnNickname()).isEqualTo(PLAYER_ONG);
    }

    // JSON 문자열을 다시 리스트로 변환하는 헬퍼 메서드 (필요시 추가)
    private List<RummikubTile> deserializeTiles(String json) {
        try {
            return objectMapper.readValue(json, new com.fasterxml.jackson.core.type.TypeReference<List<RummikubTile>>() {});
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}