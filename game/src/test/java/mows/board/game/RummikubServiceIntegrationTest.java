package mows.board.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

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
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.test.util.ReflectionTestUtils;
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
import mows.board.game.rummikub.RummikubBatchMoveRequest;
import mows.board.game.rummikub.RummikubBatchMoveResponse;
import mows.board.game.rummikub.RummikubBoardTileRequest;
import mows.board.game.rummikub.RummikubDragResponse;
import mows.board.game.rummikub.RummikubMoveRequest;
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

    @SuppressWarnings("removal")
    @MockBean
    private SimpMessagingTemplate messagingTemplate;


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

        @SuppressWarnings("null")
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

    @SuppressWarnings("null")
    private void saveBoardTile(Long gameId, int tileId, String val, double x, double y, Long setId) {
        RummikubGame game = gameRepository.getReferenceById(gameId);
        boardTileRepository.save(RummikubBoardTile.builder()
                .game(game).tileId(tileId).tileValue(val).x(x).y(y).setId(setId).build());
    }

    private String serialize(Object obj) {
        try { return objectMapper.writeValueAsString(obj); }
        catch (Exception e) { throw new RuntimeException(e); }
    }

    @SuppressWarnings("null")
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

    @SuppressWarnings("null")
    private GameRoom createRealRoom() {
        return gameRoomRepository.save(GameRoom.builder()
                .title("테스트방").hostNickname(PLAYER_WAL).gameType(GameType.RUMMIKUB)
                .maxPlayers(4).status(GameStatus.WAITING).currentPlayers(2).build());
    }

    @SuppressWarnings("null")
    private User ensureUserExists(String nickname, String email) {
        return userRepository.findByNickname(nickname)
                .orElseGet(() -> userRepository.save(User.builder().nickname(nickname).email(email).password("testpassword").build()));
    }

    @SuppressWarnings("null")
    private void ensureUserAccountStatExists(User user) {
        if (!userAccountStatRepository.existsByUser(user)) {
            userAccountStatRepository.save(UserAccountStat.builder()
                    .user(user)
                    .build()); // 빌더 내부에서 기본값(level 1, exp 0 등) 세팅됨
        }
    }

    @SuppressWarnings("null")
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

        @SuppressWarnings("null")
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

    @SuppressWarnings("null")
    @Test
    @DisplayName("7. 마지막 타일을 제출하면 게임이 종료되고 MMR이 업데이트된다")
    void submitTurn_GameEnd_And_MMR_Update() {
        // Given
        GameRoom tempRoom = createRealRoom();
        Long gameId = rummikubService.startGame(tempRoom, List.of(PLAYER_WAL, PLAYER_ONG));
        Long roomId = tempRoom.getId();

        // 초기화: startGame 시 생성된 영속성 상태를 DB에 반영
        em.flush();
        em.clear();

        // 시나리오 셋업
        setupBaseScenario(roomId, gameId);
        
        // WAL의 상태 업데이트 (등록 완료 상태 + 타일 1장만 남김)
        updatePlayerTiles(gameId, PLAYER_WAL, filterByIds(RummikubCalculator.generateInitialTiles(), List.of(43)), true);
        
        // 🚩 [개선] 테스트 시작 시점의 승자와 패배자 MMR을 각각 저장 (상대적 비교용)
        User walUser = userRepository.findByNickname(PLAYER_WAL).orElseThrow();
        UserStat walInitialStat = userStatRepository.findByUserAndGameType(walUser, GameType.RUMMIKUB).orElseThrow();
        int initialWalMmr = walInitialStat.getMmr();

        User ongUser = userRepository.findByNickname(PLAYER_ONG).orElseThrow();
        UserStat ongInitialStat = userStatRepository.findByUserAndGameType(ongUser, GameType.RUMMIKUB).orElseThrow();
        int initialOngMmr = ongInitialStat.getMmr();

        // 제출 요청 준비
        List<RummikubBoardTileRequest> board = getCurrentBoardRequests(gameId);
        board.add(createTileRequest(43, "BLACK_4", 280, 100, 1L)); 
        RummikubSubmitRequest request = RummikubSubmitRequest.builder()
                .nickname(PLAYER_WAL)
                .boardTiles(board)
                .newHand(List.of()) // 게임 종료 유도
                .build();

        // When
        // submitTurn -> processGameEnd 호출됨
        assertDoesNotThrow(() -> rummikubService.submitTurn(roomId, request));

        // Then
        em.flush();
        em.clear(); // 결과 확인을 위해 영속성 컨텍스트 초기화

        // 1. 방 상태 확인
        GameRoom updatedRoom = gameRoomRepository.findById(roomId).orElseThrow();
        assertThat(updatedRoom.getStatus()).isEqualTo(GameStatus.WAITING);

        // 2. 승자 MMR 확인: 시작 시점보다 증가했는가?
        UserStat walAfterStat = userStatRepository.findByUserAndGameType(walUser, GameType.RUMMIKUB).orElseThrow();
        assertThat(walAfterStat.getMmr()).isGreaterThan(initialWalMmr);

        // 3. 패배자 MMR 확인: 🚩 [수정] 절대값 1000이 아닌, 시작 시점보다 감소했는가?
        UserStat ongAfterStat = userStatRepository.findByUserAndGameType(ongUser, GameType.RUMMIKUB).orElseThrow();
        assertThat(ongAfterStat.getMmr()).isLessThan(initialOngMmr);

        // 4. Redis 데이터 검증: 유저 위치 복구 확인
        Object userLocation = redisTemplate.opsForValue().get("user_at_room:" + PLAYER_WAL);
        assertThat(userLocation.toString()).isEqualTo(String.valueOf(roomId));

        // 5. Redis 데이터 검증: 준비 상태 초기화 확인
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
        
        @SuppressWarnings("null")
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
        @SuppressWarnings("null")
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

    @SuppressWarnings("null")
    @Test
    @DisplayName("9. 단일 타일 드래그 시 실시간 위치 정보가 브로드캐스트된다 (DB 저장 X)")
    void recordTileMove_Broadcast_Success() {
        // Given
        GameRoom room = createRealRoom();
        Long roomId = room.getId();
        
        RummikubMoveRequest move = new RummikubMoveRequest();
        // Reflection 혹은 Setter를 통해 값 주입 (tileId: 10, toX: 150.5, toY: 200.0)
        ReflectionTestUtils.setField(move, "tileId", 10);
        ReflectionTestUtils.setField(move, "toX", 150.5);
        ReflectionTestUtils.setField(move, "toY", 200.0);
        ReflectionTestUtils.setField(move, "setId", 1L);

        // When
        rummikubService.recordTileMove(roomId, PLAYER_WAL, move);

        // Then
        ArgumentCaptor<RummikubDragResponse> captor = ArgumentCaptor.forClass(RummikubDragResponse.class);
        
        // 1. 올바른 토픽으로 전송되었는가?
        verify(messagingTemplate, times(1)).convertAndSend(
                eq("/topic/game/RUMMIKUB/" + roomId), 
                captor.capture()
        );

        // 2. 전송된 데이터가 정확한가?
        RummikubDragResponse response = captor.getValue();
        assertThat(response.getType()).isEqualTo("TILE_DRAG");
        assertThat(response.getNickname()).isEqualTo(PLAYER_WAL);
        assertThat(response.getX()).isEqualTo(150.5);
        assertThat(response.getTileId()).isEqualTo(10);
    }

    @SuppressWarnings("null")
    @Test
    @DisplayName("10. 배치 드래그(broadcast) 시 여러 타일의 좌표가 전파된다 (DB 저장 X)")
    void broadcastBatchMove_Success() {
        // Given
        Long roomId = 999L;
        RummikubMoveRequest m1 = new RummikubMoveRequest();
        ReflectionTestUtils.setField(m1, "tileId", 1);
        ReflectionTestUtils.setField(m1, "toX", 10.0);
        
        RummikubMoveRequest m2 = new RummikubMoveRequest();
        ReflectionTestUtils.setField(m2, "tileId", 2);
        ReflectionTestUtils.setField(m2, "toX", 20.0);

        RummikubBatchMoveRequest batchRequest = new RummikubBatchMoveRequest();
        ReflectionTestUtils.setField(batchRequest, "updates", List.of(m1, m2));

        // When
        rummikubService.recordBatchMove(roomId, PLAYER_WAL, batchRequest);

        // Then
        ArgumentCaptor<RummikubBatchMoveResponse> captor = ArgumentCaptor.forClass(RummikubBatchMoveResponse.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/game/RUMMIKUB/" + roomId), captor.capture());

        RummikubBatchMoveResponse response = captor.getValue();
        assertThat(response.getType()).isEqualTo("TILE_BATCH_DRAG");
        assertThat(response.getUpdates()).hasSize(2);
        assertThat(response.getUpdates().get(0).getTileId()).isEqualTo(1);
    }

    @SuppressWarnings("null")
    @Test
    @DisplayName("11. 최종 배치 이동(record) 시 DB 저장은 수행하지 않고 메시지만 전송된다")
    void recordBatchMove_Only_Broadcast() {
        // Given
        GameRoom room = createRealRoom();
        Long gameId = rummikubService.startGame(room, List.of(PLAYER_WAL, PLAYER_ONG));
        setupBaseScenario(room.getId(), gameId); // 초기 바닥 타일 ID: 40, 41, 42 (기존 X: 100, Y: 100 가정)

        RummikubMoveRequest move = new RummikubMoveRequest();
        ReflectionTestUtils.setField(move, "tileId", 40); 
        ReflectionTestUtils.setField(move, "toX", 999.0);
        ReflectionTestUtils.setField(move, "toY", 888.0);
        ReflectionTestUtils.setField(move, "setId", 5L);

        RummikubBatchMoveRequest batchRequest = new RummikubBatchMoveRequest();
        ReflectionTestUtils.setField(batchRequest, "updates", List.of(move));

        // When
        rummikubService.recordBatchMove(room.getId(), PLAYER_WAL, batchRequest);

        // Then
        // 1. DB 확인: 좌표가 업데이트되지 않고 초기 상태(예: 100.0)를 유지해야 함
        em.flush(); em.clear();
        RummikubBoardTile tileInDb = boardTileRepository.findByGameId(gameId).stream()
                .filter(t -> t.getTileId() == 40).findFirst().get();
        
        // 🚩 핵심 변경: 좌표가 999.0으로 바뀌지 않았음을 검증 (기존 setup 시의 좌표값 유지)
        assertThat(tileInDb.getX()).isNotEqualTo(999.0); 

        // 2. 메시지 전파 확인: 다른 유저들에게 좌표가 전송되었는지 확인
        ArgumentCaptor<RummikubBatchMoveResponse> captor = ArgumentCaptor.forClass(RummikubBatchMoveResponse.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/game/RUMMIKUB/" + room.getId()), captor.capture());
        
        // 전송된 메시지 내용 검증
        RummikubBatchMoveResponse response = captor.getValue();
        assertThat(response.getNickname()).isEqualTo(PLAYER_WAL);
        assertThat(response.getUpdates().get(0).getToX()).isEqualTo(999.0);
    }
}