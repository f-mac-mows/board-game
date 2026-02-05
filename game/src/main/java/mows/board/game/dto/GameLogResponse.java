package mows.board.game.dto;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import mows.board.game.entity.BaseGameLog;
import mows.board.game.entity.YachtGameLog;
import mows.board.game.rummikub.RummikubGameLog;
import mows.board.game.rummikub.RummikubGameLogResponse;
import mows.board.game.type.GameType;
import mows.board.game.type.LogAction;

@Getter
@SuperBuilder
@NoArgsConstructor
public abstract class GameLogResponse {
    private String id;
    private Long gameId;
    private GameType gameType;
    private String nickname;
    private LogAction action;
    private LocalDateTime timestamp;

    // 팩토리 메서드: 엔티티를 DTO로 변환
    public static GameLogResponse fromEntity(BaseGameLog entity) {
        // 1. 자식 객체(YachtGameLog)로 로드된 경우
        if (entity instanceof YachtGameLog yachtLog) {
            return YachtGameLogResponse.from(yachtLog);
        }

        if (entity instanceof RummikubGameLog rummikubLog) {
            return RummikubGameLogResponse.from(rummikubLog);
        }

        // 2. 부모 객체(BaseGameLog)로 로드되었지만 게임 타입이 YACHT인 경우 (과거 데이터 구제)
        if (entity.getGameType() == GameType.YACHT) {
            return YachtGameLogResponse.builder()
                    .id(entity.getId())
                    .gameId(entity.getGameId())
                    .gameType(GameType.YACHT)
                    .nickname(entity.getNickname())
                    .action(entity.getAction())
                    .timestamp(entity.getTimestamp())
                    // 상세 필드는 entity에 없으므로 null로 나가지만, 객체 자체가 null은 아님
                    .build();
        }

        // 루미큐브 과거 데이터 구제 로직도 동일하게 적용 가능
        if (entity.getGameType() == GameType.RUMMIKUB) {
            return RummikubGameLogResponse.builder()
                    .id(entity.getId())
                    .gameId(entity.getGameId())
                    .nickname(entity.getNickname())
                    .action(entity.getAction())
                    .timestamp(entity.getTimestamp())
                    .build();
        }

        // 3. 그 외 알 수 없는 타입 (null 대신 기본 뼈대만 가진 익명 객체나 에러 로그용 응답)
        return null; 
    }
}
