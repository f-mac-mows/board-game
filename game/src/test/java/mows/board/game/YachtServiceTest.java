package mows.board.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import mows.board.game.dto.YachtEvent;
import mows.board.game.entity.YachtGame;
import mows.board.game.entity.YachtScoreCard;
import mows.board.game.exception.GameException;
import mows.board.game.repository.GameLogRepository;
import mows.board.game.repository.GameRoomRepository;
import mows.board.game.repository.UserRepository;
import mows.board.game.repository.YachtGameRepository;
import mows.board.game.repository.YachtScoreCardRepository;
import mows.board.game.service.GameHistoryService;
import mows.board.game.service.GameService;
import mows.board.game.service.YachtService;
import mows.board.game.type.GameStatus;
import mows.board.game.type.YachtCategory;
import mows.board.game.util.YachtCalculator;

@ExtendWith(MockitoExtension.class)
public class YachtServiceTest {

    @InjectMocks
    private YachtService yachtService;

    @ExtendWith(MockitoExtension.class)

    @Mock private YachtGameRepository yachtGameRepository;
    @Mock private YachtScoreCardRepository scoreCardRepository;
    
    // 🔥 수정: YachtGameLogRepository -> GameLogRepository
    @Mock private GameLogRepository logRepository; 
    
    // 🔥 추가: 서비스에서 사용하는 다른 의존성들도 Mock이 필요할 수 있습니다.
    @Mock private GameRoomRepository gameRoomRepository;
    @Mock private UserRepository userRepository;
    @Mock private GameService gameService;
    @Mock private GameHistoryService gameHistoryService;

    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private HashOperations<String, Object, Object> hashOperations;
    @Mock private ValueOperations<String, Object> valueOperations;
    @Mock private SimpMessagingTemplate messagingTemplate;

    @BeforeEach
    void setUp() {
        // Redis Template 모킹 설정
        lenient().when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    @DisplayName("주사위 굴리기: 턴이 아닌 유저가 굴리면 예외 발생")
    void rollDice_NotYourTurn_Exception() {
        // given
        Long gameId = 1L;
        String user = "player1";
        YachtGame game = YachtGame.builder()
                .turnNickname("player2") // 현재 player2 턴
                .build();

        when(yachtGameRepository.findById(gameId)).thenReturn(Optional.of(game));

        // when & then
        assertThrows(GameException.class, () -> 
            yachtService.rollDice(gameId, user, List.of())
        );
    }

    @Test
    @DisplayName("점수 기록: 이미 채워진 칸에 기록하려 하면 예외 발생")
    void recordScore_AlreadyFilled_Exception() {
        // given
        Long gameId = 1L;
        String user = "player1";
        YachtGame game = YachtGame.builder()
                .turnNickname(user)
                .diceValues("1,1,1,1,1")
                .remainingRolls(1)
                .build();
        YachtScoreCard card = YachtScoreCard.builder()
                .nickname(user)
                .ones(5) // ONES 칸 미리 채우기
                .build();

        when(yachtGameRepository.findById(gameId)).thenReturn(Optional.of(game));
        when(scoreCardRepository.findByYachtGameIdAndNickname(gameId, user)).thenReturn(Optional.of(card));

        // when & then
        assertThrows(GameException.class, () -> 
            yachtService.recordScore(gameId, user, YachtCategory.ONES)
        );
    }

    @SuppressWarnings("null")
    @Test
    @DisplayName("타임아웃: 시간 초과 시 비어있는 첫 칸 0점 처리")
    void handleTimeout_Success() {
        // given
        Long gameId = 1L;
        String currentTurn = "player1";
        YachtGame game = YachtGame.builder()
                .id(gameId)
                .turnNickname(currentTurn)
                .status(GameStatus.IN_PROGRESS)
                .build();
        YachtScoreCard card = YachtScoreCard.builder()
                .nickname(currentTurn)
                .ones(null) // ONES 비워두기
                .build();

        when(yachtGameRepository.findById(gameId)).thenReturn(Optional.of(game));
        when(scoreCardRepository.findByYachtGameIdAndNickname(gameId, currentTurn)).thenReturn(Optional.of(card));
        when(scoreCardRepository.findByYachtGameId(gameId)).thenReturn(List.of(card));

        // when
        yachtService.handleTimeout(gameId);

        // then
        assertEquals(0, card.getOnes()); // ONES가 0점으로 기입되었는지 확인
        verify(messagingTemplate).convertAndSend(eq("/topic/game/YACHT/" + gameId), any(YachtEvent.class));
    }

    @Test
    @DisplayName("점수 산출 검증: 1이 3개일 때 ONES 카테고리는 3점이어야 한다")
    void calculateScore_Ones_Success() {
        // YachtCalculator를 직접 사용하는 private 메서드이므로,
        // recordScore를 통해 간접 검증하거나 ReflectionTestUtils 사용
        int[] dice = {1, 1, 1, 4, 5};
        int score = YachtCalculator.calculateSubTotal(dice, 1);
        assertEquals(3, score);
    }
}
