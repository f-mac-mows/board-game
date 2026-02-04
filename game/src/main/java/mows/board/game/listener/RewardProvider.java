package mows.board.game.listener;
import java.util.List;

import org.springframework.stereotype.Component;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import mows.board.game.entity.Reward;
import mows.board.game.entity.User;
import mows.board.game.repository.UserAccountStatRepository;
import mows.board.game.repository.UserAssetRepository;
import mows.board.game.service.MasterDataService;
import mows.board.game.service.TitleService;

@Component
@RequiredArgsConstructor
public class RewardProvider {
    private final UserAssetRepository userAssetRepository;
    private final UserAccountStatRepository accountStatRepository;
    private final TitleService titleService;
    private final MasterDataService masterDataService;
    
    @Transactional
    public void apply(User user, Reward reward) {
        if (reward == null || reward.getType() == null) return;

        switch (reward.getType()) {
            case GOLD -> userAssetRepository.findByUser(user)
                    .ifPresent(a -> a.addGold(Long.parseLong(reward.getValue())));
            case POINT -> userAssetRepository.findByUser(user)
                    .ifPresent(a -> a.addPoint(Long.parseLong(reward.getValue())));
            case EXP -> accountStatRepository.findByUser(user)
                    .ifPresent(s -> {
                        // 레벨 테이블을 넘겨주어 경험치 추가와 동시에 레벨업 체크
                        List<Reward> levelUpRewards = s.addExp(
                            Long.parseLong(reward.getValue()), 
                            masterDataService.getAccountLevelTable()
                        );
                        // 레벨업 보상이 또 있다면 재귀적으로 적용하거나 수집
                        levelUpRewards.forEach(r -> apply(user, r));
                    });
            case TITLE -> titleService.grantTitle(user, reward.getValue());
        }
    }
}