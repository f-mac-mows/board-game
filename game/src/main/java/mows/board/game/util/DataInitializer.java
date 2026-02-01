package mows.board.game.util;

import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import mows.board.game.entity.Achievement;
import mows.board.game.entity.Reward;
import mows.board.game.entity.Title;
import mows.board.game.repository.AchievementRepository;
import mows.board.game.repository.TitleRepository;
import mows.board.game.type.AchievementCategory;
import mows.board.game.type.RewardType;

@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final AchievementRepository achievementRepository;
    private final TitleRepository titleRepository;

    @Override
    @Transactional
    public void run(String... args) {
        // 1. 초기 칭호 데이터
        if (titleRepository.count() == 0) {
            List<Title> titles = List.of(
                Title.builder().code("START_DASH").name("입문자").description("보드게임 월드 입성").colorCode("#AFAFAF").build(),
                Title.builder().code("GOLD_COLLECTOR").name("황금의 손").description("골드 보상 획득자").colorCode("#FFD700").build(),
                Title.builder().code("DICE_MASTER").name("야추 마스터").description("다이스 게임의 숙련자").colorCode("#5555FF").build()
            );
            titleRepository.saveAll(titles);
        }

        // 2. 초기 업적 데이터
        if (achievementRepository.count() == 0) {
            List<Achievement> achievements = List.of(
                Achievement.builder()
                    .code("WIN_10_GAMES")
                    .category(AchievementCategory.COMBAT)
                    .title("승리를 향하여")
                    .description("게임에서 10회 승리하세요.")
                    .maxProgress(10)
                    .reward(new Reward(RewardType.GOLD, "5000", "5,000 Gold"))
                    .build(),
                Achievement.builder()
                    .code("REACH_LEVEL_10")
                    .category(AchievementCategory.SPECIAL)
                    .title("중견 게이머")
                    .description("계정 레벨 10 달성")
                    .maxProgress(10)
                    .reward(new Reward(RewardType.TITLE, "DICE_MASTER", "칭호: 야추 마스터"))
                    .build()
            );
            achievementRepository.saveAll(achievements);
        }
    }
}
