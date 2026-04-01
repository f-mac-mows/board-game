package mows.board.game.util;

import java.util.List;
import java.util.Objects;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import mows.board.game.entity.Achievement;
import mows.board.game.entity.GameMaster;
import mows.board.game.entity.LevelMaster;
import mows.board.game.entity.Quest;
import mows.board.game.entity.Reward;
import mows.board.game.entity.Title;
import mows.board.game.repository.AchievementRepository;
import mows.board.game.repository.GameHistoryRepository;
import mows.board.game.repository.GameLogRepository;
import mows.board.game.repository.GameMasterRepository;
import mows.board.game.repository.LevelMasterRepository;
import mows.board.game.repository.QuestRepository;
import mows.board.game.repository.TitleRepository;
import mows.board.game.repository.UserAccountStatRepository;
import mows.board.game.repository.UserStatRepository;
import mows.board.game.service.MasterDataService;
import mows.board.game.service.RankingService;
import mows.board.game.type.AchievementCategory;
import mows.board.game.type.AchievementCode;
import mows.board.game.type.GameType;
import mows.board.game.type.LevelType;
import mows.board.game.type.RewardType;
import mows.board.game.type.TaskType;
import mows.board.game.type.TitleCode;

@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final AchievementRepository achievementRepository;
    private final TitleRepository titleRepository;
    private final QuestRepository questRepository;

    private final GameLogRepository gameLogRepository;
    private final GameHistoryRepository gameHistoryRepository;

    private final GameMasterRepository gameMasterRepository;
    private final LevelMasterRepository levelMasterRepository;

    private final UserStatRepository userStatRepository;
    private final UserAccountStatRepository accountStatRepository;
    private final RankingService rankingService;

    private final MasterDataService masterDataService;

    @Override
    @Transactional
    public void run(String... args) {

        // // 몽고DB 데이터 초기화
        gameLogRepository.deleteAll();
        gameHistoryRepository.deleteAll();
        System.out.println("✅ MongoDB: GameLogs & GameHistories cleared.");

        // 1. 초기 칭호 데이터
        if (titleRepository.count() == 0) {
            List<Title> titles = List.of(
                Title.builder().code(TitleCode.START_DASH).name("입문자").description("보드게임 월드 입성").colorCode("#AFAFAF").build(),
                Title.builder().code(TitleCode.GOLD_COLLECTOR).name("황금의 손").description("골드 보상 획득자").colorCode("#FFD700").build(),
                Title.builder().code(TitleCode.DICE_MASTER).name("야추 마스터").description("다이스 게임의 숙련자").colorCode("#5555FF").build()
            );
            titleRepository.saveAll(Objects.requireNonNull(titles));
        }

        // 2. 초기 업적 데이터
        if (achievementRepository.count() == 0) {
            List<Achievement> achievements = List.of(
                Achievement.builder()
                    .code(AchievementCode.WIN_10_GAMES)
                    .category(AchievementCategory.COMBAT)
                    .title("승리를 향하여")
                    .description("게임에서 10회 승리하세요.")
                    .maxProgress(10)
                    .reward(new Reward(RewardType.GOLD, "5000", "5,000 Gold"))
                    .build(),
                Achievement.builder()
                    .code(AchievementCode.REACH_LEVEL_10)
                    .category(AchievementCategory.SPECIAL)
                    .title("중견 게이머")
                    .description("계정 레벨 10 달성")
                    .maxProgress(10)
                    .reward(new Reward(RewardType.TITLE, "DICE_MASTER", "칭호: 야추 마스터"))
                    .build()
            );
            achievementRepository.saveAll(Objects.requireNonNull(achievements));
        }

        // 초기 퀘스트 데이터
        if (questRepository.count() == 0) {
            List<Quest> quests = List.of(
                Quest.builder()
                    .title("게임 3판 플레이하기!")
                    .description("아무 게임이나 3판을 진행하여 보상을 받아가세요.")
                    .targetValue(3)
                    .taskType(TaskType.PLAY_COUNT)
                    .reward(new Reward(RewardType.GOLD, "5000", "5,000 Gold"))
                    .build(),
                Quest.builder()
                    .title("게임 3판 승리하기!")
                    .description("아무 게임이나 3판을 승리하여 보상을 받아가세요.")
                    .targetValue(3)
                    .taskType(TaskType.WIN_COUNT)
                    .reward(new Reward(RewardType.POINT, "5000", "5,000 POINT"))
                    .build(),
                Quest.builder()
                    .title("야추를 3판 플레이하기!")
                    .description("야추를 3판 플레이하여 보상을 받아가세요.")
                    .gameType(GameType.YACHT)
                    .targetValue(3)
                    .taskType(TaskType.WIN_COUNT)
                    .reward(new Reward(RewardType.EXP, "2000", "2,000 EXP"))
                    .build(),
                Quest.builder()
                    .title("오늘 접속하기!")
                    .description("오늘 접속하여 보상을 받으세요.")
                    .targetValue(1)
                    .taskType(TaskType.CONNECT)
                    .reward(new Reward(RewardType.GOLD, "2000000", "2,000,000 Gold"))
                    .build()
            );
            questRepository.saveAll(Objects.requireNonNull(quests));
        }

        // 3. 게임 마스터 데이터 초기화 (야추 보상 설정)
        if (gameMasterRepository.count() == 0) {
            gameMasterRepository.save(Objects.requireNonNull(GameMaster.builder()
                .gameType(GameType.YACHT)
                .winExp(100L)
                .lossExp(20L)
                .drawExp(50L)
                .winMmr(25)
                .lossMmr(15)
                .winReward(new Reward(RewardType.GOLD, "50", "50 Gold"))
                .lossReward(new Reward(RewardType.GOLD, "10", "10 Gold"))
                .drawReward(new Reward(RewardType.GOLD, "25", "25 Gold"))
                .build()));
            System.out.println("✅ GameMaster: YACHT settings initialized.");
        }

        if (gameMasterRepository.findById(GameType.RUMMIKUB).isEmpty()) {
            gameMasterRepository.save(Objects.requireNonNull(GameMaster.builder()
                .gameType(GameType.RUMMIKUB)
                .winExp(150L) // 루미큐브가 플레이 시간이 더 기니까 경험치를 더 줌
                .lossExp(30L)
                .drawExp(70L)
                .winMmr(30)
                .lossMmr(20)
                .winReward(new Reward(RewardType.GOLD, "100", "100 Gold"))
                .lossReward(new Reward(RewardType.GOLD, "20", "20 Gold"))
                .drawReward(new Reward(RewardType.GOLD, "50", "50 Gold"))
                .build()));
        }


        // 4. 레벨 마스터 데이터 초기화 (계정 및 게임 레벨)
        if (levelMasterRepository.count() == 0) {
            List<LevelMaster> levels = List.of(
                // 계정 레벨 (ACCOUNT)
                LevelMaster.builder().levelType(LevelType.ACCOUNT).level(1).requiredExp(100L)
                    .reward(new Reward(RewardType.GOLD, "100", "Lv.1 달성 보상")).build(),
                LevelMaster.builder().levelType(LevelType.ACCOUNT).level(2).requiredExp(250L)
                    .reward(new Reward(RewardType.GOLD, "200", "Lv.2 달성 보상")).build(),
                LevelMaster.builder().levelType(LevelType.ACCOUNT).level(3).requiredExp(500L)
                    .reward(new Reward(RewardType.TITLE, TitleCode.START_DASH.name(), "칭호: 입문자")).build(),

                // 게임별 레벨 (GAME - YACHT)
                LevelMaster.builder().levelType(LevelType.GAME).gameType(GameType.YACHT).level(1).requiredExp(50L)
                    .reward(new Reward(RewardType.POINT, "10", "야추 하수 보상")).build(),
                LevelMaster.builder().levelType(LevelType.GAME).gameType(GameType.YACHT).level(2).requiredExp(150L)
                    .reward(new Reward(RewardType.POINT, "30", "야추 중수 보상")).build()
            );
            levelMasterRepository.saveAll(Objects.requireNonNull(levels));
            System.out.println("✅ LevelMaster: Level tables initialized.");
        }
        syncRankingsToRedis();

        masterDataService.reload();
        System.out.println("✅ MasterDataService cache reloaded.");
    }

    private void syncRankingsToRedis() {
        System.out.println("🔄 Syncing rankings to Redis...");

        // 통합 계정 레벨 및 판수 동기화
        accountStatRepository.findAll().forEach(stat -> {
            rankingService.updateAllRankings(
                Objects.requireNonNull(stat.getUser().getNickname()),
                null, // gameType
                null, // mmr
                null, // gameLevel
                stat.getLevel(),
                stat.getTotalGamesPlayed() // 판수 정보가 있다면 추가
            );
        });

        // 게임별 MMR 및 레벨 동기화
        userStatRepository.findAll().forEach(stat -> {
            rankingService.updateAllRankings(
                Objects.requireNonNull(stat.getUser().getNickname()),
                stat.getGameType(),
                stat.getMmr(),
                stat.getLevel(),
                null, // accountLevel (이미 위에서 함)
                null  // totalPlayed (없음)
            );
        });

        System.out.println("✅ Redis Ranking Sync Completed.");
    }
}
