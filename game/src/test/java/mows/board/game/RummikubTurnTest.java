package mows.board.game;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.lenient;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Assertions;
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

import com.fasterxml.jackson.databind.ObjectMapper;

import mows.board.game.entity.GameRoom;
import mows.board.game.entity.User;
import mows.board.game.repository.GameLogRepository;
import mows.board.game.repository.GameRoomRepository;
import mows.board.game.repository.UserRepository;
import mows.board.game.rummikub.RummikubService;
import mows.board.game.rummikub.RummikubSubmitRequest;
import mows.board.game.rummikub.RummikubTile;
import mows.board.game.rummikub.RummikubValidator;
import mows.board.game.rummikub.entity.RummikubGame;
import mows.board.game.rummikub.entity.RummikubPlayer;
import mows.board.game.rummikub.repository.RummikubBoardTileRepository;
import mows.board.game.rummikub.repository.RummikubGameRepository;
import mows.board.game.rummikub.repository.RummikubPlayerRepository;
import mows.board.game.service.GameHistoryService;
import mows.board.game.service.GameService;
import mows.board.game.type.GameStatus;

@ExtendWith(MockitoExtension.class)
public class RummikubTurnTest {

    @InjectMocks
    private RummikubService rummikubService;

    @Mock private RummikubGameRepository gameRepository;
    @Mock private RummikubPlayerRepository playerRepository;
    @Mock private UserRepository userRepository;
    @Mock private RummikubBoardTileRepository boardTileRepository;
    @Mock private GameLogRepository logRepository;
    @Mock private SimpMessagingTemplate messagingTemplate;
    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private ValueOperations<String, Object> valueOperations;
    @Mock private RummikubValidator validator;
    @Mock private GameRoomRepository gameRoomRepository;
    @Mock private GameService gameService;
    @Mock private GameHistoryService gameHistoryService;
    
    @Spy private ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("정상 제출 시: 현재 턴이 다음 플레이어의 닉네임으로 변경되어야 함")
    void shouldChangeTurnToNextPlayerAfterSubmit() {
        // Given
        Long gameId = 100L;
        String p1 = "player1";
        String p2 = "player2";
        RummikubGame game = createMockGameWithTwoPlayers(p1, p2);
        
        RummikubSubmitRequest request = RummikubSubmitRequest.builder()
                .nickname(p1)
                .boardTiles(new ArrayList<>())
                .newHand(List.of(RummikubTile.builder().id(1).build())) // 손패 남김 (게임종료 방지)
                .build();

        // Mocking
        setupCommonMocks(gameId, game);

        // When
        rummikubService.submitTurn(gameId, request);

        // Then
        Assertions.assertEquals(p2, game.getCurrentTurnNickname());
    }

    @Test
    @DisplayName("4인 게임: 마지막 플레이어가 제출하면 다시 첫 번째 플레이어로 턴이 돌아와야 함")
    void shouldRotateTurnCorrectyForFourPlayers() {
        // Given
        Long gameId = 100L;
        List<String> nicknames = List.of("p1", "p2", "p3", "p4");
        RummikubGame game = createMockGameWithFourPlayers(nicknames);
        game.setCurrentTurnNickname("p4"); // 마지막 주자

        RummikubSubmitRequest request = RummikubSubmitRequest.builder()
                .nickname("p4")
                .boardTiles(new ArrayList<>())
                .newHand(List.of(RummikubTile.builder().id(1).build()))
                .build();

        // Mocking
        setupCommonMocks(gameId, game);

        // When
        rummikubService.submitTurn(gameId, request);

        // Then
        Assertions.assertEquals("p1", game.getCurrentTurnNickname());
    }

    private void setupCommonMocks(Long gameId, RummikubGame game) {
        // lenient()를 붙여서 호출되지 않더라도 예외가 발생하지 않게 합니다.
        lenient().when(gameRepository.findGameDetail(gameId)).thenReturn(Optional.of(game));
        lenient().when(validator.validateTable(anyList())).thenReturn(true);
        lenient().when(validator.validateInitialMeld(anyList(), anySet())).thenReturn(true);
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        lenient().when(userRepository.findByNickname(anyString())).thenReturn(Optional.of(User.builder().build()));
        lenient().when(playerRepository.findByGameIdAndNickname(eq(gameId), anyString()))
                .thenAnswer(inv -> game.getPlayers().stream()
                        .filter(p -> p.getNickname().equals(inv.getArgument(1)))
                        .findFirst());
    }

    private RummikubGame createMockGameWithTwoPlayers(String p1, String p2) {
        GameRoom room = createMockRoom();
        RummikubGame game = RummikubGame.builder()
                .gameRoom(room).currentTurnNickname(p1).status(GameStatus.IN_PROGRESS)
                .players(new ArrayList<>()).tilePool("[]").build();
        ReflectionTestUtils.setField(game, "id", 100L);

        game.getPlayers().add(RummikubPlayer.builder().nickname(p1).handTiles("[{\"id\":1}]").game(game).turnOrder(0).hasMelded(true).build());
        game.getPlayers().add(RummikubPlayer.builder().nickname(p2).handTiles("[{\"id\":2}]").game(game).turnOrder(1).hasMelded(true).build());
        return game;
    }

    private RummikubGame createMockGameWithFourPlayers(List<String> nicks) {
        GameRoom room = createMockRoom();
        RummikubGame game = RummikubGame.builder()
                .gameRoom(room).status(GameStatus.IN_PROGRESS)
                .players(new ArrayList<>()).tilePool("[]").build();
        ReflectionTestUtils.setField(game, "id", 100L);

        for (int i = 0; i < nicks.size(); i++) {
            game.getPlayers().add(RummikubPlayer.builder()
                    .nickname(nicks.get(i)).handTiles("[{\"id\":1}]").game(game).turnOrder(i).hasMelded(true).build());
        }
        return game;
    }

    private GameRoom createMockRoom() {
        GameRoom room = GameRoom.builder().build();
        ReflectionTestUtils.setField(room, "id", 1L);
        return room;
    }
}