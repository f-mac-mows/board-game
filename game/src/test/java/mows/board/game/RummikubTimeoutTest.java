package mows.board.game;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import mows.board.game.entity.GameRoom;
import mows.board.game.entity.User;
import mows.board.game.repository.GameLogRepository;
import mows.board.game.repository.GameRoomRepository;
import mows.board.game.repository.UserRepository;
import mows.board.game.rummikub.RummikubBoardTileRequest;
import mows.board.game.rummikub.RummikubService;
import mows.board.game.rummikub.RummikubTile;
import mows.board.game.rummikub.TileColor;
import mows.board.game.rummikub.entity.RummikubGame;
import mows.board.game.rummikub.entity.RummikubPlayer;
import mows.board.game.rummikub.repository.RummikubBoardTileRepository;
import mows.board.game.rummikub.repository.RummikubGameRepository;
import mows.board.game.rummikub.repository.RummikubPlayerRepository;
import mows.board.game.service.GameHistoryService;
import mows.board.game.type.GameStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class RummikubTimeoutTest {

    @InjectMocks
    private RummikubService rummikubService;

    @Mock private RummikubGameRepository gameRepository;
    @Mock private RummikubPlayerRepository playerRepository;
    @Mock private RummikubBoardTileRepository boardTileRepository;
    @Mock private GameLogRepository logRepository;
    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private ValueOperations<String, Object> valueOperations;
    @Mock private GameRoomRepository gameRoomRepository;
    @Mock private UserRepository userRepository;
    @Mock private SimpMessagingTemplate messagingTemplate;
    @Mock private GameHistoryService gameHistoryService;

    // 🔥 핵심: ObjectMapper를 Mock하지 않고 실제 Spy로 사용하여 직렬화/역직렬화 수행
    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

@Test
    @DisplayName("루미큐브 타임아웃: 스냅샷 기반 원복 및 패널티 드로우 검증")
    void handleTimeout_Success() throws Exception {
        // Given
        Long roomId = 1L;
        String nickname = "player1";
        Long gameId = 100L;

        // 1. 타일 풀 및 스냅샷 준비
        List<RummikubTile> poolList = new ArrayList<>();
        poolList.add(RummikubTile.builder().id(99).number(7).color(TileColor.RED).build());
        String mockPoolJson = objectMapper.writeValueAsString(poolList);

        List<RummikubBoardTileRequest> snapshotDtos = List.of(
            createBoardTileRequest(1, "RED_10", 100.0, 100.0, 1L)
        );
        String mockSnapshotJson = objectMapper.writeValueAsString(snapshotDtos);

        // 2. 엔티티 생성 및 ID 강제 주입
        RummikubGame game = createMockGame(nickname, mockPoolJson);
        ReflectionTestUtils.setField(game, "id", gameId); // ID 주입

        RummikubPlayer player = game.getPlayers().get(0);
        ReflectionTestUtils.setField(player, "id", 200L); // Player ID도 주입
        ReflectionTestUtils.setField(player, "turnOrder", 0);

        // 3. Stubbing: 인자 매칭을 최소화하여 121라인 통과 보장
        // drawTile에서 다시 조회할 때 동일한 game 객체 반환
        when(gameRepository.findGameDetail(any())).thenReturn(Optional.of(game));
        
        // 🚩 121라인 에러 방어: 어떤 ID나 닉네임이 들어와도 준비된 player 반환
        when(playerRepository.findByGameIdAndNickname(any(), any()))
                .thenReturn(Optional.of(player));
        
        when(valueOperations.get(anyString())).thenReturn(mockSnapshotJson);
        
        // 부가적인 Mock
        lenient().when(userRepository.findByNickname(anyString())).thenReturn(Optional.of(mock(User.class)));
        lenient().when(redisTemplate.getExpire(anyString(), any())).thenReturn(60L);
        lenient().doNothing().when(messagingTemplate).convertAndSend(anyString(), any(Object.class));

        // When
        rummikubService.handleTimeout(roomId);

        // Then
        // 1. 패널티 드로우 검증 (99번 타일)
        String handJson = player.getHandTiles();
        List<RummikubTile> updatedHand = objectMapper.readValue(handJson, new TypeReference<>() {});
        org.junit.jupiter.api.Assertions.assertTrue(updatedHand.stream().anyMatch(t -> t.getId() == 99), 
            "타임아웃 시 풀의 타일이 손패로 들어와야 합니다.");

        // 2. 보드 복구 확인
        verify(boardTileRepository, atLeastOnce()).saveAll(anyList());
    }

    private RummikubBoardTileRequest createBoardTileRequest(int id, String val, double x, double y, long setId) {
        RummikubBoardTileRequest req = new RummikubBoardTileRequest();
        req.setTileId(id); req.setTileValue(val); req.setX(x); req.setY(y); req.setSetId(setId);
        return req;
    }

    private RummikubGame createMockGame(String nickname, String poolJson) {
        GameRoom room = GameRoom.builder().id(1L).status(GameStatus.IN_PROGRESS).build();
        RummikubGame game = RummikubGame.builder()
                .currentTurnNickname(nickname)
                .tilePool(poolJson) 
                .gameRoom(room)
                .status(GameStatus.IN_PROGRESS)
                .players(new ArrayList<>())
                .build();
        
        ReflectionTestUtils.setField(game, "id", 100L);

        RummikubPlayer player = RummikubPlayer.builder()
                .nickname(nickname)
                .handTiles("[]")
                .turnOrder(0)
                .game(game)
                .build();
        
        game.getPlayers().add(player);
        return game;
    }
}