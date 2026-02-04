package mows.board.game.scheduler;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class QuestScheduler {

    // 만약 0시에 만료된 퀘스트를 DB에서 명시적으로 지우거나 상태를 '실패'로 바꾼다면 사용합니다.
    // 현재 구조에서는 assignedDate가 날짜별로 쌓이므로 굳이 지우지 않아도 
    // 다음날 getDailyQuests 호출 시 새로운 5개가 생성됩니다.

    @Scheduled(cron = "0 0 0 * * *", zone = "Asia/Seoul")
    public void dailyQuestNotification() {
        try {
            log.info("KST 00:00 - 일일 퀘스트 갱신 시점입니다.");
            // 필요 시: 오래된 미완료 퀘스트 삭제 로직 등 추가
        } catch (Exception e) {
            log.error("Job Failed! Reason: {}", e.getMessage());
            // 필요하다면 여기서 관리자에게 알람(Slack 등) 발송
        }
    }
}
