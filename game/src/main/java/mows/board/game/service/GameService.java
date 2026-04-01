package mows.board.game.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import mows.board.game.entity.GameMaster;
import mows.board.game.entity.LevelMaster;
import mows.board.game.entity.Reward;
import mows.board.game.entity.User;
import mows.board.game.entity.UserAccountStat;
import mows.board.game.entity.UserStat;
import mows.board.game.event.GameEndEvent;
import mows.board.game.listener.RewardProvider;
import mows.board.game.repository.UserAccountStatRepository;
import mows.board.game.repository.UserStatRepository;
import mows.board.game.type.GameType;

@Service
@RequiredArgsConstructor
public class GameService {
    private final MasterDataService masterDataService;
    private final UserStatRepository userStatRepository;
    private final UserAccountStatRepository accountStatRepository;
    private final RewardProvider rewardProvider;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public void processCommonGameEnd(@NonNull GameType gameType, List<User> participants, User winner) {
        GameMaster master = masterDataService.getGameSetting(gameType);
        List<LevelMaster> gameLevels = masterDataService.getGameLevelTable();
        List<LevelMaster> accLevels = masterDataService.getAccountLevelTable();

        for (User user : participants) {
            String result = (winner == null) ? "DRAW" : (user.equals(winner) ? "WIN" : "LOSS");
            List<Reward> rewardsToGive = new ArrayList<>();

            // 1. 게임별 스탯 & 레벨업 보상
            UserStat gStat = userStatRepository.findByUserAndGameType(user, gameType)
                    .orElseGet(() -> userStatRepository.save(Objects.requireNonNull(UserStat.builder().user(user).gameType(gameType).build())));
            rewardsToGive.addAll(gStat.updateMatchResult(result, master, gameLevels));

            // 2. 계정 스탯 & 레벨업 보상
            UserAccountStat aStat = accountStatRepository.findByUser(user).orElseThrow();
            rewardsToGive.addAll(aStat.updateMatchResult(result, master, accLevels));

            // 3. 판당 보상 (Match Reward)
            rewardsToGive.add(getMatchReward(result, master));

            // 4. 일괄 보상 지급
            rewardsToGive.forEach(r -> rewardProvider.apply(user, r));

            // 5. 퀘스트/업적 업데이트 이벤트 발행
            eventPublisher.publishEvent(new GameEndEvent(Objects.requireNonNull(user.getId()), gameType, result));
        }
    }

    private Reward getMatchReward(String result, GameMaster master) {
        return switch (result) {
            case "WIN" -> master.getWinReward();
            case "LOSS" -> master.getLossReward();
            default -> master.getDrawReward();
        };
    }
}