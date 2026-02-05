package mows.board.game.rummikub;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import mows.board.game.dto.GameLogResponse;

import java.util.List;

@Getter
@SuperBuilder
@NoArgsConstructor
public class RummikubGameLogResponse extends GameLogResponse {
    
    // 이동하거나 조작된 타일 정보
    private Integer tileId;
    
    // 시작 좌표 (손패에서 나올 경우 null 가능)
    private Integer fromX;
    private Integer fromY;
    
    // 목적지 좌표 (바닥에 놓일 경우)
    private Integer toX;
    private Integer toY;
    
    // 세트 단위 액션(예: 세트 완성)일 경우 포함될 타일 리스트
    private List<Integer> tileIds;

    // 엔티티 -> DTO 변환 팩토리 메서드
    public static RummikubGameLogResponse from(RummikubGameLog entity) {
        return RummikubGameLogResponse.builder()
                .id(entity.getId())
                .gameId(entity.getGameId())
                .gameType(entity.getGameType())
                .nickname(entity.getNickname())
                .action(entity.getAction())
                .timestamp(entity.getTimestamp())
                // 루미큐브 전용 필드
                .tileId(entity.getTileId())
                .fromX(entity.getFromX())
                .fromY(entity.getFromY())
                .toX(entity.getToX())
                .toY(entity.getToY())
                .tileIds(entity.getTileIds())
                .build();
    }
}