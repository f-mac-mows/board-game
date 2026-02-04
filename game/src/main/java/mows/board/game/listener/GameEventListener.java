package mows.board.game.listener;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import mows.board.game.event.GameEndEvent;
import mows.board.game.service.AchievementService;
import mows.board.game.service.QuestService;
import mows.board.game.type.AchievementCode;
import mows.board.game.type.TaskType;

@Component
@RequiredArgsConstructor
public class GameEventListener {
    private final QuestService questService;
    private final AchievementService achievementService;

    @EventListener
    public void handleGameEnd(GameEndEvent event) {
        boolean isWin = "WIN".equals(event.result());
        
        // 퀘스트 업데이트
        questService.updateProgress(event.userId(), TaskType.PLAY_COUNT, event.gameType(), 1);
        if (isWin) questService.updateProgress(event.userId(), TaskType.WIN_COUNT, event.gameType(), 1);

        // 업적 업데이트 (예: WIN_10_GAMES 등)
        if (isWin) achievementService.updateProgress(event.userId(), AchievementCode.WIN_10_GAMES, 1);
    }
}