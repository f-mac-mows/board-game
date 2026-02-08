package mows.board.game.service;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.ArrayList;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import mows.board.game.dto.GameLogResponse;
import mows.board.game.entity.BaseGameLog;
import mows.board.game.repository.GameLogRepository;
import mows.board.game.rummikub.RummikubGameLog;
import mows.board.game.rummikub.RummikubGameLogResponse;
import mows.board.game.type.GameType;
import mows.board.game.type.LogAction;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GameLogService {

    private final GameLogRepository logRepository;

    /**
     * 공통 로그 조회 메서드 (야추 압축 및 루미큐브 대응)
     */
    public List<GameLogResponse> getGameLogs(GameType gameType, Long gameId, String lastId) {
        // 루미큐브 복기용은 페이지네이션 없이 전체를 가져오는 경우가 많으므로 사이즈 조정
        int pageSize = (gameType == GameType.RUMMIKUB) ? 200 : 20;
        Pageable pageable = PageRequest.of(0, pageSize);
        
        List<BaseGameLog> entities;
        if (lastId == null || lastId.isEmpty()) {
            entities = logRepository.findByGameTypeAndGameIdOrderByIdAsc(gameType, gameId, pageable);
        } else {
            entities = logRepository.findByGameTypeAndGameIdAndIdGreaterThanOrderByIdAsc(gameType, gameId, lastId, pageable);
        }

        List<GameLogResponse> logs = entities.stream()
                .map(GameLogResponse::fromEntity) // 여기서 다형성에 의해 RummikubGameLogResponse가 생성됨
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        // 게임 타입별 후처리 분기
        if (gameType == GameType.YACHT) {
            return limitConsecutiveKeeps(logs, 5);
        }

        return logs;
    }

    /**
 * 루미큐브 턴 단위 복기 전용 API
 * TILE_MOVE 등 불필요한 로그는 제외하고 핵심 액션만 반환
 */
public List<RummikubGameLogResponse> getRummikubReplayLogs(Long gameId) {
    // 1. 해당 게임의 모든 로그 조회 (ID순)
    List<BaseGameLog> entities = logRepository.findByGameTypeAndGameIdOrderByIdAsc(
        GameType.RUMMIKUB, gameId
    );

    // 2. 핵심 액션만 필터링하여 변환
    return entities.stream()
            .filter(e -> e instanceof RummikubGameLog)
            .map(e -> (RummikubGameLog) e)
            .filter(log -> 
                log.getAction() == LogAction.TURN_SUBMIT || // 조합 제출 (가장 중요)
                log.getAction() == LogAction.DRAW_TILE   || // 타일 뽑기
                log.getAction() == LogAction.TIMEOUT     || // 타임 아웃
                log.getAction() == LogAction.GAME_END        // 게임 종료
            )
            .map(RummikubGameLogResponse::from)
            .collect(Collectors.toList());
    }

    /**
     * 야추(Yacht) 전용 KEEP 로그 압축 로직
     */
    private List<GameLogResponse> limitConsecutiveKeeps(List<GameLogResponse> logs, int maxCount) {
        if (logs.isEmpty()) return logs;

        List<GameLogResponse> result = new ArrayList<>();
        List<GameLogResponse> keepBuffer = new ArrayList<>();
        String lastNickname = "";

        for (GameLogResponse log : logs) {
            if (log.getAction() == LogAction.KEEP) {
                if (keepBuffer.isEmpty() || log.getNickname().equals(lastNickname)) {
                    keepBuffer.add(log);
                } else {
                    flushKeepBuffer(result, keepBuffer, maxCount);
                    keepBuffer.add(log);
                }
                lastNickname = log.getNickname();
            } else {
                flushKeepBuffer(result, keepBuffer, maxCount);
                result.add(log);
                lastNickname = "";
            }
        }
        flushKeepBuffer(result, keepBuffer, maxCount);
        return result;
    }

    private void flushKeepBuffer(List<GameLogResponse> result, List<GameLogResponse> buffer, int maxCount) {
        if (!buffer.isEmpty()) {
            int start = Math.max(0, buffer.size() - maxCount);
            for (int i = start; i < buffer.size(); i++) {
                result.add(buffer.get(i));
            }
            buffer.clear();
        }
    }
}