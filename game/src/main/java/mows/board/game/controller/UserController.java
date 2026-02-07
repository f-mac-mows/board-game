package mows.board.game.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mows.board.game.dto.CreateNicknameRequest;
import mows.board.game.dto.EssentialProfileResponse;
import mows.board.game.dto.UserGameDataResponse;
import mows.board.game.dto.UserSettingRequest;
import mows.board.game.dto.UserSettingResponse;
import mows.board.game.service.UserService;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    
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

        userService.completeProfile(email, request.getNickname());
        return ResponseEntity.ok("닉네임 설정 완료");
    }

    @GetMapping("/me")
    public ResponseEntity<EssentialProfileResponse> getMyInfo(@AuthenticationPrincipal String email) {
        EssentialProfileResponse profile = userService.getUserProfile(email);
        return ResponseEntity.ok(profile);
    }

    @GetMapping("/game-data")
    public ResponseEntity<UserGameDataResponse> getMyData(@AuthenticationPrincipal String email) {
        UserGameDataResponse data = userService.getUserData(email);
        return ResponseEntity.ok(data);
    }

    @GetMapping("/settings")
    public ResponseEntity<UserSettingResponse> getMySetting(@AuthenticationPrincipal String email) {
        UserSettingResponse response = userService.getUserSetting(email);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/settings/update")
    @Transactional
    public ResponseEntity<UserSettingResponse> upateSettings(
        @RequestBody UserSettingRequest request,
        @AuthenticationPrincipal String email)  {
        
        UserSettingResponse response = userService.updateUserSetting(email, request);
        return ResponseEntity.ok(response);
    }
}
