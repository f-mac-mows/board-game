package mows.board.game.service;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import mows.board.game.dto.DiceStatusResponse;
import mows.board.game.dto.KeepIndicesRequest;
import mows.board.game.dto.ScoreCardResponse;
import mows.board.game.dto.YachtEvent;
import mows.board.game.dto.YachtResultResponse;
import mows.board.game.entity.GameRoom;
import mows.board.game.entity.User;
import mows.board.game.entity.UserAsset;
import mows.board.game.entity.UserStat;
import mows.board.game.entity.YachtGame;
import mows.board.game.entity.YachtGameLog;
import mows.board.game.entity.YachtScoreCard;
import mows.board.game.exception.GameException;
import mows.board.game.repository.UserRepository;
import mows.board.game.repository.GameLogRepository;
import mows.board.game.repository.GameRoomRepository;
import mows.board.game.repository.UserAssetRepository;
import mows.board.game.repository.UserStatRepository;
import mows.board.game.repository.YachtGameRepository;
import mows.board.game.repository.YachtScoreCardRepository;
import mows.board.game.type.AchievementCode;
import mows.board.game.type.GameErrorCode;
import mows.board.game.type.GameStatus;
import mows.board.game.type.GameType;
import mows.board.game.type.LogAction;
import mows.board.game.type.TaskType;
import mows.board.game.type.YachtCategory;
import mows.board.game.util.YachtCalculator;

@Service
@RequiredArgsConstructor
public class YachtService {
    private final YachtGameRepository yachtGameRepository;
    private final YachtScoreCardRepository scoreCardRepository;
    private final GameLogRepository logRepository;
    private final UserRepository userRepository;
    private final UserStatRepository userStatRepository;
    private final UserAssetRepository userAssetRepository;
    private final RedisTemplate<String, Object> redisTemplate;
    private final SimpMessagingTemplate messagingTemplate;
    private final GameRoomRepository gameRoomRepository;
    private final AchievementService achievementService;
    private final QuestService questService;
    private final GameHistoryService gameHistoryService;

    private static final String GAME_STATUS_KEY = "yacht:status:";
    private final Random random = new Random();

    @Transactional
    public YachtGame startGame(GameRoom room, List<String> participants) {
        yachtGameRepository.findByGameRoomIdAndStatus(room.getId(), GameStatus.IN_PROGRESS)
        .ifPresent(oldGame -> {
            oldGame.setStatus(GameStatus.FINISHED);
            yachtGameRepository.save(oldGame);
        });

        YachtGame game = YachtGame.builder()
                .gameRoom(room)
                .turnNickname(participants.get(0))
                .diceValues("e,e,e,e,e")
                .status(GameStatus.IN_PROGRESS)
                .build();

        YachtGame savedGame = yachtGameRepository.save(game);

        for (String nickname : participants) {
            YachtScoreCard card = YachtScoreCard.builder()
                    .yachtGame(game)
                    .nickname(nickname)
                    .build();
            scoreCardRepository.save(card);
        }

        return savedGame;
    }

    public void updateKeepStatus(Long gameId, String sender, List<Integer> keepIndices) {
        YachtGame game = yachtGameRepository.findById(gameId)
            .orElseThrow(() -> new IllegalArgumentException("게임을 찾을 수 없습니다."));
    
        // 현재 주사위 상태 ("1,2,3,4,5" 등)를 리스트로 변환
        List<Integer> currentDiceValues = Arrays.stream(game.getDiceValues().split(","))
                .filter(s -> !s.equals("e")) // 'e'가 아닌 것만 처리
                .map(Integer::parseInt)
                .toList();

        // keepIndices(인덱스)를 바탕으로 실제 눈금(diceValues) 추출
        List<Integer> actualDiceValues = keepIndices.stream()
            .filter(idx -> idx >= 0 && idx < currentDiceValues.size())
            .map(currentDiceValues::get)
            .collect(Collectors.toList());

        Long ttl = redisTemplate.getExpire("yacht:timer:" + gameId, TimeUnit.SECONDS);
    
        messagingTemplate.convertAndSend("/topic/game/" + gameId, KeepIndicesRequest.builder()
                .type(YachtEvent.EventType.KEEP_UPDATED)
                .sender(sender)
                .keepIndices(keepIndices)
                .remainingSeconds(ttl != null && ttl > 0 ? ttl : 0) // 필드 추가 필요
                .build());

        Optional<YachtGameLog> lastLog = logRepository.findTopByGameTypeAndGameIdOrderByTimestampDesc(GameType.YACHT, gameId);
        if (lastLog.isPresent() && 
            lastLog.get().getAction() == LogAction.KEEP && 
            lastLog.get().getNickname().equals(sender) &&
            Objects.equals(lastLog.get().getDiceValues(), actualDiceValues)) {
            return; // 중복 로그 방지
        }

        logRepository.save(YachtGameLog.builder()
                .gameId(gameId)
                .gameType(GameType.YACHT)
                .nickname(sender)
                .action(LogAction.KEEP)
                .diceValues(actualDiceValues)
                .timestamp(LocalDateTime.now())
                .build());
    }

    @Transactional
    public void rollDice(Long gameId, String userNickname, List<Integer> keepIndices) {
        YachtGame game = yachtGameRepository.findById(gameId)
                .orElseThrow(() -> new IllegalArgumentException("게임을 찾을 수 없습니다."));

        if (!game.getTurnNickname().equals(userNickname)) {
            throw new GameException(GameErrorCode.NOT_YOUR_TURN, "현재 당신의 차례가 아닙니다.");
        }

        if (game.getRemainingRolls() <= 0) {
            throw new GameException(GameErrorCode.NO_MORE_ROLLS, "주사위를 더 이상 굴릴 수 없습니다.");
        }

        String[] currentDiceStr = game.getDiceValues().split(",");
        int[] dice = new int[5];

        for (int i = 0; i < 5; i++) {
            if (currentDiceStr[i].equals("e") || (keepIndices == null || !keepIndices.contains(i))) {
                dice[i] = random.nextInt(6) + 1;
            } else {
                dice[i] = Integer.parseInt(currentDiceStr[i]);
            }
        }

        String newDiceValues = Arrays.stream(dice).mapToObj(String::valueOf).collect(Collectors.joining(","));
        game.setDiceValues(newDiceValues);
        game.setRemainingRolls(game.getRemainingRolls() - 1);

        // Redis 캐싱
        String redisKey = GAME_STATUS_KEY + gameId;
        redisTemplate.opsForHash().put(redisKey, "lastDice", newDiceValues);
        redisTemplate.opsForHash().put(redisKey, "remaining", String.valueOf(game.getRemainingRolls()));
        redisTemplate.expire(redisKey, 45, TimeUnit.MINUTES);

        logRepository.save(YachtGameLog.builder().gameId(gameId).gameType(GameType.YACHT).nickname(userNickname).action(LogAction.ROLL)
                .diceValues(Arrays.stream(dice).boxed().toList()).timestamp(LocalDateTime.now()).build());

        startTurnTimer(gameId);

        sendGameEvent(gameId, YachtEvent.builder()
            .type(YachtEvent.EventType.DICE_ROLLED)
            .sender(userNickname)
            .data(new DiceStatusResponse(Arrays.stream(dice).boxed().toList(), game.getRemainingRolls(), game.getTurnNickname()))
            .build());
    }

    @Transactional
    public void recordScore(Long gameId, String nickname, YachtCategory category) {
        YachtGame game = yachtGameRepository.findById(gameId).orElseThrow();
            
        if (!game.getTurnNickname().equals(nickname)) throw new IllegalStateException("당신의 턴이 아닙니다.");
        if (game.getDiceValues().contains("e")) throw new IllegalStateException("주사위를 먼저 굴려야 합니다.");

        YachtScoreCard scoreCard = scoreCardRepository.findByYachtGameIdAndNickname(gameId, nickname).orElseThrow();
        int[] dice = Arrays.stream(game.getDiceValues().split(",")).mapToInt(Integer::parseInt).toArray();

        int score = calculateScore(dice, category);
        applyScoreToCard(scoreCard, category, score);
        updateTotalAndBonus(scoreCard);

        clearTurnTimer(gameId);
        endTurn(game);

        logRepository.save(YachtGameLog.builder().gameId(gameId).gameType(GameType.YACHT).nickname(nickname).action(LogAction.RECORD)
                .category(category).diceValues(Arrays.stream(dice).boxed().toList()).timestamp(LocalDateTime.now()).build());

        List<YachtScoreCard> allCards = scoreCardRepository.findByYachtGameId(gameId);
        boolean finished = isGameFinished(allCards);
        
        if (finished) {
            processGameEnd(game, allCards);

            YachtResultResponse finalResult = getFinalResult(gameId);

            messagingTemplate.convertAndSend("/topic/game/" + gameId, YachtEvent.builder()
                    .type(YachtEvent.EventType.GAME_OVER)
                    .sender(nickname)
                    .data(finalResult) 
                    .build());
        } else {
            startTurnTimer(gameId);

            List<ScoreCardResponse> dtoList = allCards.stream()
            .map(ScoreCardResponse::from)
            .toList();

            sendGameEvent(gameId, YachtEvent.builder()
                .type(YachtEvent.EventType.SCORE_RECORDED)
                .sender(nickname)
                .data(dtoList)
                .nextTurn(game.getTurnNickname())
                .build());
        }
    }

    @Transactional
    private void processGameEnd(YachtGame game, List<YachtScoreCard> cards) {
        YachtScoreCard p1 = cards.get(0);
        YachtScoreCard p2 = cards.get(1);
        
        String winner = "DRAW";
        if (p1.getTotalScore() > p2.getTotalScore()) winner = p1.getNickname();
        else if (p2.getTotalScore() > p1.getTotalScore()) winner = p2.getNickname();
    
        game.setStatus(GameStatus.FINISHED);
        game.setWinnerNickname(winner);

        // MongoDB 전적 기록
        List<Long> playerIds = cards.stream()
            .map(card -> userRepository.findByNickname(card.getNickname()).map(User::getId).orElse(null))
            .filter(Objects::nonNull)
            .toList();
            
        Long winnerId = userRepository.findByNickname(winner).map(User::getId).orElse(null);
        
        gameHistoryService.recordGame(
            game.getId(),
            GameType.YACHT,
            playerIds, 
            winnerId, 
            Map.of("p1Score", p1.getTotalScore(), "p2Score", p2.getTotalScore())
        );

        // 퀘스트 및 업적 업데이트 연동
        for (YachtScoreCard card : cards) {
            User user = userRepository.findByNickname(card.getNickname()).orElseThrow();
            Long userId = user.getId();
            boolean isWinner = winner.equals(card.getNickname());

            // 전반적인 플레이 카운트 상승
            questService.updateProgress(userId, TaskType.PLAY_COUNT, GameType.YACHT, 1);
            
            // 승리했을 경우 승리 퀘스트 상승
            if (isWinner) {
                questService.updateProgress(userId, TaskType.WIN_COUNT, GameType.YACHT, 1);
                achievementService.updateProgress(userId, AchievementCode.WIN_10_GAMES, 1);
            }
            
            // 유저 기본 전적/자산 업데이트
            updatePlayerResult(card.getNickname(), winner);
        }

        // 방 및 유저 세션 초기화
        GameRoom room = game.getGameRoom();
        Long originalRoomId = null;

        if (room != null) {
            originalRoomId = room.getId();
            room.backToWaiting();
            gameRoomRepository.save(room);

            String readyKey = String.format("room:%d:ready", room.getId());
            
            for (YachtScoreCard card : cards) {
                String nickname = card.getNickname();
                
                // [중요] 1. 유저의 위치 정보를 다시 '방 번호'로 복구
                // 게임 ID로 바뀌어 있던 유저의 상태를 다시 방 번호로 돌려줘야 AuthProvider 가드를 통과합니다.
                redisTemplate.opsForValue().set("user_at_room:" + nickname, String.valueOf(room.getId()), 24, TimeUnit.HOURS);
                
                // 2. 준비 상태 초기화
                redisTemplate.opsForHash().put(readyKey, nickname, "false");
            }
        }

        logRepository.save(YachtGameLog.builder().gameId(game.getId()).gameType(GameType.YACHT).action(LogAction.GAME_END)
                .nickname(winner).diceValues(List.of(p1.getTotalScore(), p2.getTotalScore()))
                .timestamp(LocalDateTime.now()).build());

        redisTemplate.delete(GAME_STATUS_KEY + game.getId());
        redisTemplate.delete("yacht:timer:" + game.getId());;

        messagingTemplate.convertAndSend("/topic/game/" + game.getId(), YachtEvent.builder()
            .type(YachtEvent.EventType.GAME_OVER)
            .sender("SYSTEM")
            .roomId(originalRoomId)
            .data(getFinalResult(game.getId())) 
            .build());
    }

    @Transactional
    public void handleTimeout(Long gameId) {
        YachtGame game = yachtGameRepository.findById(gameId)
                .orElseThrow(() -> new IllegalArgumentException("게임을 찾을 수 없습니다."));
        
        // 게임이 이미 종료된 상태라면 무시
        if (game.getStatus() == GameStatus.FINISHED) return;

        String currentTurn = game.getTurnNickname();
        YachtScoreCard card = scoreCardRepository.findByYachtGameIdAndNickname(gameId, currentTurn)
                .orElseThrow(() -> new IllegalArgumentException("점수판을 찾을 수 없습니다."));

        // 비어있는 칸 찾기
        YachtCategory autoCategory = findFirstEmptyCategory(card);

        // 0점 기입
        applyScoreToCard(card, autoCategory, 0);
        
        // 총점 업데이트
        updateTotalAndBonus(card);

        // MongoDB에 타임아웃 로그 기록
        logRepository.save(YachtGameLog.builder()
                .gameId(gameId)
                .gameType(GameType.YACHT)
                .nickname(currentTurn)
                .action(LogAction.TIMEOUT_AUTO_RECORD)
                .category(autoCategory)
                .timestamp(LocalDateTime.now())
                .build());

        // 턴 종료 처리
        endTurn(game);

        // 모든 유저에게 타임아웃 발생 및 턴 전환 알림
        sendGameEvent(gameId, YachtEvent.builder()
            .type(YachtEvent.EventType.TURN_CHANGED)
            .sender("SYSTEM")
            .data(currentTurn + "님의 시간 초과로 " + autoCategory.getLabel() + " 항목이 0점 처리되었습니다.")
            .nextTurn(game.getTurnNickname())
            .build());

        // 다음 유저를 위한 새 타이머 시작
        List<YachtScoreCard> allCards = scoreCardRepository.findByYachtGameId(gameId);
        if (!isGameFinished(allCards)) {
            startTurnTimer(gameId);
        } else {
            processGameEnd(game, allCards);
        }
    }

    public YachtResultResponse getFinalResult(Long gameId) {
        List<YachtScoreCard> cards = scoreCardRepository.findByYachtGameId(gameId);
        
        if (cards.isEmpty()) {
            throw new GameException(GameErrorCode.DATA_NOT_FOUND, "게임 결과 데이터를 찾을 수 없습니다.");
        }

        List<ScoreCardResponse> dtoList = cards.stream()
            .map(ScoreCardResponse::from)
            .toList();

        // 2인 게임 기준 승자 판별
        YachtScoreCard p1 = cards.get(0);
        YachtScoreCard p2 = cards.get(1);
        
        String winner = "WINNER_IS_DRAW";
        boolean isDraw = true;
        
        if (p1.getTotalScore() > p2.getTotalScore()) {
            winner = p1.getNickname();
            isDraw = false;
        } else if (p2.getTotalScore() > p1.getTotalScore()) {
            winner = p2.getNickname();
            isDraw = false;
        }

        return YachtResultResponse.builder()
                .scoreCards(dtoList)
                .winnerNickname(winner)
                .isDraw(isDraw)
                .build();
    }
    
    // === helper Mothods ===
    private void updatePlayerResult(String nickname, String winnerNickname) {
        User user = userRepository.findByNickname(nickname).orElseThrow();
        UserStat stat = userStatRepository.findByUserAndGameType(user, GameType.YACHT)
                .orElseGet(() -> userStatRepository.save(UserStat.builder().user(user).gameType(GameType.YACHT).build()));
        UserAsset asset = userAssetRepository.findByUser(user)
                .orElseGet(() -> userAssetRepository.save(UserAsset.builder().user(user).gold(0L).point(0L).build()));

        if (winnerNickname.equals("DRAW")) {
            stat.addDraw();;
            asset.setPoint(asset.getPoint() + 25);
            asset.setGold(asset.getGold() + 15);
        } else if (winnerNickname.equals(nickname)) {
            stat.addWin();
            asset.setPoint(asset.getPoint() + 40);
            asset.setGold(asset.getGold() + 20);
        } else {
            stat.addLoss();
            asset.setPoint(asset.getPoint() + 10);
            asset.setGold(asset.getGold() + 10);
        }
        
        // 레벨업 체크 (예: 레벨당 1000 exp)
        if (stat.getExp() >= stat.getLevel() * 1000) {
            stat.setLevel(stat.getLevel() + 1);
        }
    }

    private int calculateScore(int[] dice, YachtCategory category) {
        return switch (category) {
            case ONES -> YachtCalculator.calculateSubTotal(dice, 1);
            case TWOS -> YachtCalculator.calculateSubTotal(dice, 2);
            case THREES -> YachtCalculator.calculateSubTotal(dice, 3);
            case FOURS -> YachtCalculator.calculateSubTotal(dice, 4);
            case FIVES -> YachtCalculator.calculateSubTotal(dice, 5);
            case SIXES -> YachtCalculator.calculateSubTotal(dice, 6);
            case CHOICE -> YachtCalculator.calculateSum(dice);
            case FOUR_OF_A_KIND -> YachtCalculator.calculateFourOfAKind(dice);
            case FULL_HOUSE -> YachtCalculator.calculateFullHouse(dice);
            case SMALL_STRAIGHT -> YachtCalculator.calculateSmallStraight(dice);
            case LARGE_STRAIGHT -> YachtCalculator.calculateLargeStraight(dice);
            case YACHT -> YachtCalculator.calculateYacht(dice);
            default -> throw new IllegalArgumentException("Invalid category");
        };
    }

    private void applyScoreToCard(YachtScoreCard card, YachtCategory category, int score) {
        if (category == null) {
            throw new GameException(GameErrorCode.INVALID_CATEGORY);
        }
        switch (category) {
            case ONES -> { if(card.getOnes() != null) throw new GameException(GameErrorCode.ALREADY_FILLED, "Ones"); card.setOnes(score); }
            case TWOS -> { if(card.getTwos() != null) throw new GameException(GameErrorCode.ALREADY_FILLED, "Twos"); card.setTwos(score); }
            case THREES -> { if(card.getThrees() != null) throw new GameException(GameErrorCode.ALREADY_FILLED, "Threes"); card.setThrees(score); }
            case FOURS -> { if(card.getFours() != null) throw new GameException(GameErrorCode.ALREADY_FILLED, "Fours"); card.setFours(score); }
            case FIVES -> { if(card.getFives() != null) throw new GameException(GameErrorCode.ALREADY_FILLED, "Fives"); card.setFives(score); }
            case SIXES -> { if(card.getSixes() != null) throw new GameException(GameErrorCode.ALREADY_FILLED, "Sixes"); card.setSixes(score); }
            case CHOICE -> { if(card.getChoice() != null) throw new GameException(GameErrorCode.ALREADY_FILLED, "Choice"); card.setChoice(score); }
            case FOUR_OF_A_KIND -> { if(card.getFourOfAKind() != null) throw new GameException(GameErrorCode.ALREADY_FILLED, "4Kind"); card.setFourOfAKind(score); }
            case FULL_HOUSE -> { if(card.getFullHouse() != null) throw new GameException(GameErrorCode.ALREADY_FILLED, "FullHouse"); card.setFullHouse(score); }
            case SMALL_STRAIGHT -> { if(card.getSmallStraight() != null) throw new GameException(GameErrorCode.ALREADY_FILLED, "S-Straight"); card.setSmallStraight(score); }
            case LARGE_STRAIGHT -> { if(card.getLargeStraight() != null) throw new GameException(GameErrorCode.ALREADY_FILLED, "L-Straight"); card.setLargeStraight(score); }
            case YACHT -> { if(card.getYacht() != null) throw new GameException(GameErrorCode.ALREADY_FILLED, "Yacht"); card.setYacht(score); }
            default -> throw new GameException(GameErrorCode.INVALID_CATEGORY);
        }
    }

    private void updateTotalAndBonus(YachtScoreCard card) {
        int upperSum = Objects.requireNonNullElse(card.getOnes(), 0) + Objects.requireNonNullElse(card.getTwos(), 0) +
                       Objects.requireNonNullElse(card.getThrees(), 0) + Objects.requireNonNullElse(card.getFours(), 0) +
                       Objects.requireNonNullElse(card.getFives(), 0) + Objects.requireNonNullElse(card.getSixes(), 0);
        int bonus = (upperSum >= 63) ? 35 : 0;
        int lowerSum = Objects.requireNonNullElse(card.getChoice(), 0) + Objects.requireNonNullElse(card.getSmallStraight(), 0) +
                       Objects.requireNonNullElse(card.getLargeStraight(), 0) + Objects.requireNonNullElse(card.getFullHouse(), 0) +
                       Objects.requireNonNullElse(card.getFourOfAKind(), 0) + Objects.requireNonNullElse(card.getYacht(), 0);
        card.setTotalScore(upperSum + bonus + lowerSum);
    }

    private void endTurn(YachtGame game) {
        game.setDiceValues("e,e,e,e,e");
        game.setRemainingRolls(3);
        List<YachtScoreCard> cards = scoreCardRepository.findByYachtGameId(game.getId());
        String nextTurn = cards.stream().map(YachtScoreCard::getNickname)
                .filter(name -> !name.equals(game.getTurnNickname())).findFirst().orElse(game.getTurnNickname());
        game.setTurnNickname(nextTurn);
    }

    private boolean isGameFinished(List<YachtScoreCard> cards) {
        for (YachtScoreCard card : cards) {
            if (card.getOnes() == null || card.getTwos() == null || card.getThrees() == null ||
                card.getFours() == null || card.getFives() == null || card.getSixes() == null ||
                card.getChoice() == null || card.getFourOfAKind() == null || card.getFullHouse() == null ||
                card.getSmallStraight() == null || card.getLargeStraight() == null || card.getYacht() == null) return false;
        }
        return true;
    }

    private void startTurnTimer(Long gameId) {
        redisTemplate.opsForValue().set("yacht:timer:" + gameId, "running", 45, TimeUnit.SECONDS);
    }

    private void clearTurnTimer(Long gameId) {
        redisTemplate.delete("yacht:timer:" + gameId);
    }

    private YachtCategory findFirstEmptyCategory(YachtScoreCard card) {
        if (card.getOnes() == null) return YachtCategory.ONES;
        if (card.getTwos() == null) return YachtCategory.TWOS;
        if (card.getThrees() == null) return YachtCategory.THREES;
        if (card.getFours() == null) return YachtCategory.FOURS;
        if (card.getFives() == null) return YachtCategory.FIVES;
        if (card.getSixes() == null) return YachtCategory.SIXES;
        if (card.getChoice() == null) return YachtCategory.CHOICE;
        if (card.getFourOfAKind() == null) return YachtCategory.FOUR_OF_A_KIND;
        if (card.getFullHouse() == null) return YachtCategory.FULL_HOUSE;
        if (card.getSmallStraight() == null) return YachtCategory.SMALL_STRAIGHT;
        if (card.getLargeStraight() == null) return YachtCategory.LARGE_STRAIGHT;
        if (card.getYacht() == null) return YachtCategory.YACHT;

        throw new IllegalStateException("모든 점수판이 이미 채워져 있습니다.");
    }

    private void sendGameEvent(Long gameId, YachtEvent event) {
    // 메시지를 보낼 때마다 현재 Redis 타이머의 TTL을 조회
        Long ttl = redisTemplate.getExpire("yacht:timer:" + gameId, TimeUnit.SECONDS);
        // event 객체에 현재 남은 시간을 포함 (DTO에 필드 추가 필요)
        event.setRemainingSeconds(ttl != null && ttl > 0 ? ttl : 0);
        
        messagingTemplate.convertAndSend("/topic/game/" + gameId, event);
    }
}