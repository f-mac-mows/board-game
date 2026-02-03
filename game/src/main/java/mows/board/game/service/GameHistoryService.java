package mows.board.game.service;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import mows.board.game.entity.GameHistory;
import mows.board.game.entity.UserAsset;
import mows.board.game.exception.GameException;
import mows.board.game.repository.GameHistoryRepository;
import mows.board.game.repository.UserAssetRepository;
import mows.board.game.type.GameErrorCode;
import mows.board.game.type.GameType;

@Service
@RequiredArgsConstructor
public class GameHistoryService {

    private final GameHistoryRepository gameHistoryRepository;
    private final UserAssetRepository userAssetRepository;

    /**
     * 전적 저장 (게임 종료 시 호출)
     */
    public void recordGame(Long gameId, GameType gameType, List<Long> playerIds, Long winnerId, Map<String, Object> detail) {
        GameHistory history = GameHistory.builder()
                .gameId(gameId)
                .gameType(gameType)
                .playerIds(playerIds)
                .winnerId(winnerId)
                .gameDetail(detail)
                .build();
        gameHistoryRepository.save(history);
    }

    /**
     * 특정 유저의 최근 전적 조회
     */
    public List<GameHistory> getRecentHistories(Long userId) {
        // playerIds 리스트에 userId가 포함된 것을 최신순으로 10개 조회
        return gameHistoryRepository.findTop10ByPlayerIdsContainingOrderByCreatedAtDesc(userId);
    }

    @Transactional
    public void processDoubleReward(String id, Long userId) {
        // 1. 전적 데이터 조회
        GameHistory history = gameHistoryRepository.findById(id)
                .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND));

        // 2. 권한 확인 (해당 게임의 참여자인지)
        if (!history.getPlayerIds().contains(userId)) {
            throw new GameException(GameErrorCode.INVALID_ARGUMENT, "해당 게임의 참여자가 아닙니다.");
        }

        // 3. 이미 보상을 받았는지 체크 및 상태 변경 (Domain Logic 호출)
        history.markAsRewarded();
        
        // 4. 실제 보상 지급 로직 (자산 업데이트)
        // 예: 승리 시 기본 보상의 추가분을 더해줌 (비즈니스 정책에 따라 구현)
        applyBonusAssets(userId, history);

        // 5. 변경된 상태 저장
        gameHistoryRepository.save(history);
    }

    // TODO 보상 로직 만들기
    private void applyBonusAssets(Long userId, GameHistory history) {
        UserAsset asset = userAssetRepository.findByUserId(userId)
                .orElseThrow(() -> new GameException(GameErrorCode.DATA_NOT_FOUND));
        
        // 추가 보상 수치 설정 (기본 보상의 100%를 더 주는 방식 등)
        asset.addPoint(20); 
        asset.addGold(10);
        userAssetRepository.save(asset);
    }
}
