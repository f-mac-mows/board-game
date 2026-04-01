package mows.board.game.listener;

import java.util.Objects;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import mows.board.game.entity.User;
import mows.board.game.entity.UserAccountStat;
import mows.board.game.entity.UserStat;
import mows.board.game.event.GameEndEvent;
import mows.board.game.repository.UserAccountStatRepository;
import mows.board.game.repository.UserRepository;
import mows.board.game.repository.UserStatRepository;
import mows.board.game.service.AchievementService;
import mows.board.game.service.QuestService;
import mows.board.game.service.RankingService;
import mows.board.game.type.AchievementCode;
import mows.board.game.type.TaskType;

@Component
@RequiredArgsConstructor
public class GameEventListener {
    private final QuestService questService;
    private final AchievementService achievementService;
    private final RankingService rankingService;
    
    private final UserRepository userRepository;
    private final UserStatRepository userStatRepository;
    private final UserAccountStatRepository accountStatRepository;

    @EventListener
    @Transactional
    public void handleGameEnd(GameEndEvent event) {
        boolean isWin = "WIN".equals(event.result());

        User user = userRepository.findById(event.userId()).orElseThrow(() -> new IllegalArgumentException("존재하지 않는 유저입니다."));

        // 퀘스트 업데이트
        questService.updateProgress(event.userId(), TaskType.PLAY_COUNT, event.gameType(), 1);
        if (isWin) questService.updateProgress(event.userId(), TaskType.WIN_COUNT, event.gameType(), 1);

        // 업적 업데이트 (예: WIN_10_GAMES 등)
        if (isWin) achievementService.updateProgress(event.userId(), AchievementCode.WIN_10_GAMES, 1);

        // 3. 실시간 랭킹 업데이트 (Redis)
        updateRedisRanking(user, event);

    }

    private void updateRedisRanking(User user, GameEndEvent event) {
        
        // 유저의 최신 게임 스탯 조회
        UserStat gameStat = userStatRepository.findByUserAndGameType(user, event.gameType())
                .orElse(null);
        
        // 유저의 최신 계정 스탯 조회
        UserAccountStat accountStat = accountStatRepository.findByUser(user)
                .orElse(null);

        if (gameStat != null && accountStat != null) {
            String nickname = accountStat.getUser().getNickname();
            
            // Redis 랭킹 시스템에 최신 점수 반영
            rankingService.updateAllRankings(
                Objects.requireNonNull(nickname),
                event.gameType(),
                gameStat.getMmr(),
                gameStat.getLevel(),
                accountStat.getLevel(),
                accountStat.getTotalGamesPlayed()
            );
        }
    }
}