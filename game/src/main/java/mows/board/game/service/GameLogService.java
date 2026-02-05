package mows.board.game.service;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import mows.board.game.dto.GameLogResponse;
import mows.board.game.entity.BaseGameLog;
import mows.board.game.repository.GameLogRepository;
import mows.board.game.type.GameType;
import mows.board.game.type.LogAction;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GameLogService {

    private final GameLogRepository logRepository;

    public List<GameLogResponse> getGameLogs(GameType gameType, Long gameId, String lastId) {
        // 한 번에 20개씩 끊어서 가져옴
        Pageable pageable = PageRequest.of(0, 20);
        
        List<BaseGameLog> entities;
        if (lastId == null || lastId.isEmpty()) {
            // 처음 조회 로그 20개
            entities = logRepository.findByGameTypeAndGameIdOrderByIdAsc(gameType, gameId, pageable);
        } else {
            // lastId보다 미래인 20개
            entities = logRepository.findByGameTypeAndGameIdAndIdGreaterThanOrderByIdAsc(gameType, gameId, lastId, pageable);
        }

        List<GameLogResponse> logs = entities.stream()
                .map(GameLogResponse::fromEntity)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        // KEEP 압축 로직 적용
        return limitConsecutiveKeeps(logs, 5);
    }

    /**
     * 연속된 KEEP 로그를 사용자별로 최대 maxCount개만 유지하도록 압축합니다.
     */
    private List<GameLogResponse> limitConsecutiveKeeps(List<GameLogResponse> logs, int maxCount) {
        if (logs.isEmpty()) return logs;

        List<GameLogResponse> result = new java.util.ArrayList<>();
        List<GameLogResponse> keepBuffer = new java.util.ArrayList<>();
        String lastNickname = "";

        for (GameLogResponse log : logs) {
            if (log.getAction() == LogAction.KEEP) {
                // 동일 유저의 연속된 KEEP인 경우 버퍼에 추가
                if (keepBuffer.isEmpty() || log.getNickname().equals(lastNickname)) {
                    keepBuffer.add(log);
                } else {
                    // 유저가 바뀌면 이전 유저의 버퍼에서 최근 5개만 비우고 새 유저 시작
                    flushKeepBuffer(result, keepBuffer, maxCount);
                    keepBuffer.add(log);
                }
                lastNickname = log.getNickname();
            } else {
                // KEEP이 아닌 액션(ROLL, RECORD 등)이 나오면 버퍼 비우고 현재 로그 추가
                flushKeepBuffer(result, keepBuffer, maxCount);
                result.add(log);
                lastNickname = ""; // 연속성 끊김
            }
        }
        // 남은 버퍼 처리
        flushKeepBuffer(result, keepBuffer, maxCount);

        return result;
    }

    private void flushKeepBuffer(List<GameLogResponse> result, List<GameLogResponse> buffer, int maxCount) {
        if (!buffer.isEmpty()) {
            // 최근 순(마지막)으로 maxCount개만 추출
            int start = Math.max(0, buffer.size() - maxCount);
            for (int i = start; i < buffer.size(); i++) {
                result.add(buffer.get(i));
            }
            buffer.clear();
        }
    }

    public List<GameLogResponse> getRummikubLogs(Long gameId) {
        // 루미큐브는 복기를 위해 순서대로 전체 로그를 가져오는 경우가 많음
        List<BaseGameLog> entities = logRepository.findByGameTypeAndGameIdOrderByIdAsc(
            GameType.RUMMIKUB, gameId
        );

        return entities.stream()
                .map(GameLogResponse::fromEntity)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }
}