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
    
    // 🔥 실제 JSON 로직을 위해 Spy 사용
    @Spy private ObjectMapper objectMapper = new ObjectMapper();
    
    @Mock private GameRoomRepository gameRoomRepository;
    @Mock private UserRepository userRepository;
    @Mock private SimpMessagingTemplate messagingTemplate;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @SuppressWarnings("unchecked")
    @Test
    @DisplayName("루미큐브 타임아웃: 스냅샷 기반 원복 및 패널티 드로우 검증")
    void handleTimeout_Success() throws Exception {
        // Given
        Long roomId = 1L;
        String nickname = "player1";

        // 1. 데이터 준비: 바닥 스냅샷용 (Dummies)
        List<RummikubBoardTileRequest> snapshotDtos = new ArrayList<>();
        snapshotDtos.add(new RummikubBoardTileRequest());
        String mockSnapshotJson = "{\"type\":\"snapshot\"}"; 

        // 2. 데이터 준비: 타일 풀용 (반드시 가변 ArrayList여야 함)
        List<RummikubTile> poolList = new ArrayList<>();
        poolList.add(RummikubTile.builder()
                .id(99).number(7).color(TileColor.RED)
                .build());
        String mockPoolJson = "{\"type\":\"pool\"}"; 

        // 3. Jackson Mock 설정 (ClassCastException 방지를 위해 입력값별 분리)
        doReturn(snapshotDtos).when(objectMapper).readValue(eq(mockSnapshotJson), any(TypeReference.class));
        doReturn(poolList).when(objectMapper).readValue(eq(mockPoolJson), any(TypeReference.class));

        // 4. 게임 및 플레이어 엔티티 생성
        RummikubGame game = createMockGame(nickname, mockPoolJson);
        
        // 5. Repository Mock 설정
        when(gameRepository.findGameDetail(roomId)).thenReturn(Optional.of(game));
        when(valueOperations.get(anyString())).thenReturn(mockSnapshotJson);
        
        RummikubPlayer player = game.getPlayers().get(0);
        when(playerRepository.findByGameIdAndNickname(anyLong(), eq(nickname))).thenReturn(Optional.of(player));

        // 6. broadcastGameState 내 유저 조회 Mock 추가 (GameException 방지)
        User mockUser = User.builder()
                .nickname(nickname)
                .email("test@example.com")
                .build();
        when(userRepository.findByNickname(nickname)).thenReturn(Optional.of(mockUser));

        // When
        rummikubService.handleTimeout(roomId);

        // Then
        // 1. 바닥 타일 복구 확인
        verify(boardTileRepository).deleteByGameId(anyLong());
        verify(boardTileRepository).saveAll(anyList());
        
        // 2. [수정] save(any) 검증 대신, 객체의 상태 변화를 확인합니다.
        // player1의 손패에 타일(ID: 99)이 추가되었는지 확인
        String handTiles = player.getHandTiles();
        org.junit.jupiter.api.Assertions.assertTrue(handTiles.contains("99"), 
            "타임아웃 패널티로 인해 손패에 타일 99번이 추가되어야 합니다.");

        // 3. 로그 저장 확인
        verify(logRepository, atLeastOnce()).save(any());
    }

    private RummikubGame createMockGame(String nickname, String poolJson) {
        GameRoom room = GameRoom.builder()
                .id(1L)
                .status(GameStatus.IN_PROGRESS)
                .build();

        RummikubGame game = RummikubGame.builder()
                .currentTurnNickname(nickname)
                .tilePool(poolJson) 
                .gameRoom(room)
                .status(GameStatus.IN_PROGRESS)
                .players(new ArrayList<>())
                .boardTiles(new ArrayList<>())
                .build();
        
        // 생성자가 protected이므로 빌더 후 Reflection으로 ID 주입
        ReflectionTestUtils.setField(game, "id", 100L);

        RummikubPlayer player = RummikubPlayer.builder()
                .nickname(nickname)
                .handTiles("[]")
                .game(game)
                .build();
        
        game.getPlayers().add(player);
        return game;
    }
}