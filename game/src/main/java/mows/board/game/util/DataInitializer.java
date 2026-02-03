package mows.board.game.util;

import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import mows.board.game.entity.Achievement;
import mows.board.game.entity.Quest;
import mows.board.game.entity.Reward;
import mows.board.game.entity.Title;
import mows.board.game.repository.AchievementRepository;
import mows.board.game.repository.GameHistoryRepository;
import mows.board.game.repository.GameLogRepository;
import mows.board.game.repository.QuestRepository;
import mows.board.game.repository.TitleRepository;
import mows.board.game.type.AchievementCategory;
import mows.board.game.type.AchievementCode;
import mows.board.game.type.GameType;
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

    @Override
    @Transactional
    public void run(String... args) {

        // 몽고DB 데이터 초기화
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
            titleRepository.saveAll(titles);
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
            achievementRepository.saveAll(achievements);
        }

        // 초기 퀘스트 데이터
        if (questRepository.count() == 0) {
            List<Quest> quests = List.of(
                Quest.builder()
                    .title("Test")
                    .description("this is testsss")
                    .gameType(GameType.YACHT)
                    .targetValue(3)
                    .taskType(TaskType.PLAY_COUNT)
                    .reward(new Reward(RewardType.GOLD, "5000", "5,000 Gold"))
                    .build(),
                Quest.builder()
                    .title("테스트")
                    .description("this is testsss")
                    .gameType(GameType.YACHT)
                    .targetValue(3)
                    .taskType(TaskType.WIN_COUNT)
                    .reward(new Reward(RewardType.POINT, "5000", "5,000 POINT"))
                    .build(),
                Quest.builder()
                    .title("텥스틑")
                    .description("this is testsss")
                    .gameType(GameType.YACHT)
                    .targetValue(3)
                    .taskType(TaskType.SPECIFIC_GAME)
                    .reward(new Reward(RewardType.EXP, "2000", "2,000 EXP"))
                    .build(),
                Quest.builder()
                    .title("퉤스튀")
                    .description("this is testsss")
                    .gameType(GameType.YACHT)
                    .targetValue(3)
                    .taskType(TaskType.CONNECT)
                    .reward(new Reward(RewardType.GOLD, "2000000", "2,000,000 Gold"))
                    .build()
            );
            questRepository.saveAll(quests);
        }
    }
}
