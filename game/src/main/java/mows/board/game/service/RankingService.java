package mows.board.game.service;

import java.util.*;
import java.util.stream.Collectors;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import mows.board.game.dto.RankingResponse;
import mows.board.game.repository.UserTitleRepository;
import mows.board.game.type.GameType;

@Service
@RequiredArgsConstructor
public class RankingService {
    
    private final RedisTemplate<String, Object> redisTemplate;
    private final UserTitleRepository userTitleRepository;

    private static final String RANK_USER_LEVEL = "ranking:user:level";
    private static final String RANK_USER_PLAYED = "ranking:user:played";
    private static final String RANK_GAME_PREFIX = "ranking:game:";

    /**
     * 실시간 점수 업데이트 (게임 종료 시 엔진에서 호출)
     */
    public void updateAllRankings(@NonNull String nickname, GameType gameType, Integer mmr, Integer gameLevel, Integer accountLevel, Integer totalPlayed) {
        if (accountLevel != null) redisTemplate.opsForZSet().add(RANK_USER_LEVEL, nickname, accountLevel);
        if (totalPlayed != null) redisTemplate.opsForZSet().add(RANK_USER_PLAYED, nickname, totalPlayed);
        
        if (gameType != null) {
            if (mmr != null) redisTemplate.opsForZSet().add(RANK_GAME_PREFIX + gameType + ":mmr", nickname, mmr);
            if (gameLevel != null) redisTemplate.opsForZSet().add(RANK_GAME_PREFIX + gameType + ":level", nickname, gameLevel);
        }
    }

    /**
     * 랭킹 조회
     */
    @Transactional(readOnly = true)
    public List<RankingResponse> getRanking(@NonNull String key, int page, int size) {
        int start = page * size;
        int end = start + size - 1;

        // 1. Redis에서 페이징 범위의 닉네임과 점수 획득
        Set<ZSetOperations.TypedTuple<Object>> range = redisTemplate.opsForZSet().reverseRangeWithScores(key, start, end);
        if (range == null || range.isEmpty()) return List.of();

        List<String> nicknames = range.stream()
                .map(tuple -> (String) tuple.getValue())
                .toList();

        // 2. 닉네임 리스트로 '장착 중인 칭호'를 한 번에 조회 (Bulk Fetch)
        // UserTitle 엔티티를 통해 해당 유저들의 장착 칭호를 Map으로 변환
        Map<String, String> titleMap = userTitleRepository.findByUserNicknameInAndIsEquippedTrue(nicknames).stream()
                .collect(Collectors.toMap(
                    ut -> ut.getUser().getNickname(),
                    ut -> ut.getTitle().getName(),
                    (existing, replacement) -> existing // 혹시 모를 중복 방지
                ));

        // 3. 결과 조립
        List<RankingResponse> result = new ArrayList<>();
        int currentRank = start + 1;

        for (ZSetOperations.TypedTuple<Object> tuple : range) {
            String nick = (String) tuple.getValue();
            long score = Objects.requireNonNull(tuple.getScore()).longValue();
            
            // Map에서 칭호를 찾고, 없으면 기본값 설정
            String equippedTitle = titleMap.getOrDefault(nick, null);

            result.add(RankingResponse.builder()
                    .rank(currentRank++)
                    .nickname(nick)
                    .title(equippedTitle)
                    .score(score)
                    .build());
        }
        return result;
    }
}