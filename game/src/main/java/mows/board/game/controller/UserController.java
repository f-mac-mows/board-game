package mows.board.game.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mows.board.game.dto.CreateNicknameRequest;
import mows.board.game.dto.UserProfileReponse;
import mows.board.game.entity.User;
import mows.board.game.repository.UserRepository;
import mows.board.game.service.UserService;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final UserRepository userRepository;
    
    @PatchMapping("/nickname")
    @Transactional
    public ResponseEntity<String> updateNickname(@Valid @RequestBody CreateNicknameRequest request,
                                                @AuthenticationPrincipal Object principal) {
        
        String email;
        if (principal instanceof OAuth2User) {
            email = ((OAuth2User) principal).getAttribute("email");
        } else if (principal instanceof String) {
            email = (String) principal;
        } else {
            throw new IllegalArgumentException("지원하지 않는 인증 방식입니다.");
        }

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));
        
        if (userRepository.existsByNickname(request.getNickname())) {
            return ResponseEntity.badRequest().body("이미 사용 중인 닉네임입니다.");
        }

        user.updateNickname(request.getNickname());
        user.setProfileCompleted(true);
        
        return ResponseEntity.ok("닉네임 설정 완료");
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileReponse> getMyInfo(@AuthenticationPrincipal String email) {
        UserProfileReponse profile = userService.getUserProfile(email);
        return ResponseEntity.ok(profile);
    }
}
