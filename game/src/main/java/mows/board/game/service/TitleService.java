package mows.board.game.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import mows.board.game.entity.Title;
import mows.board.game.entity.User;
import mows.board.game.entity.UserTitle;
import mows.board.game.repository.TitleRepository;
import mows.board.game.repository.UserTitleRepository;

@Service
@Transactional
@RequiredArgsConstructor
public class TitleService {

    private final TitleRepository titleRepository;
    private final UserTitleRepository userTitleRepository;

    /**
     * 유저가 칭호를 획득함 (업적 보상 등에서 호출)
     */
    public void grantTitle(User user, String titleCode) {
        Title title = titleRepository.findByCode(titleCode)
                .orElseThrow(() -> new EntityNotFoundException("존재하지 않는 칭호 코드:" + titleCode));

        if (!userTitleRepository.existsByUserAndTitle(user, title)) {
            System.out.println("칭호 추가: " + titleCode);
            userTitleRepository.save(new UserTitle(user, title));
        }
    }

    /**
     * 칭호 장착 변경
     */
    public void equipTitle(Long userId, String titleCode) {
        // 기존 장착 중인 칭호 모두 해제
        userTitleRepository.findAllByUserIdAndIsEquippedTrue(userId)
            .forEach(ut -> ut.updateEquipped(false));

        // 새로운 칭호 장착
        UserTitle target = userTitleRepository.findByUserIdAndTitleCode(userId, titleCode)
            .orElseThrow(() -> new IllegalArgumentException("보유하지 않은 칭호입니다."));

        target.updateEquipped(true);
    }
}
