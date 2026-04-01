package mows.board.game.controller;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.NonNull;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mows.board.game.config.JwtTokenProvider;
import mows.board.game.dto.EmailRequest;
import mows.board.game.dto.EmailVerifyRequest;
import mows.board.game.dto.EssentialProfileResponse;
import mows.board.game.dto.LoginRequest;
import mows.board.game.dto.SignUpRequest;
import mows.board.game.entity.User;
import mows.board.game.service.EmailService;
import mows.board.game.service.LogoutService;
import mows.board.game.service.UserService;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;
    private final LogoutService logoutService;
    private final EmailService emailService;
    private final RedisTemplate<String, Object> redisTemplate;
    private final JwtTokenProvider tokenProvider;

    @PostMapping("/refresh")
    public ResponseEntity<?> refreshToken(@CookieValue(value = "refreshToken", required = false) String refreshToken) {
        // Refresh Token 존재 여부 및 유효성 검사
        if (refreshToken == null || !tokenProvider.validateToken(refreshToken)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Refresh Token이 유효하지 않습니다.");
        }

        String email = tokenProvider.getEmail(refreshToken);
        
        // Redis에 저장된 토큰과 일치하는지 확인 (보안 강화)
        String savedToken = (String) redisTemplate.opsForValue().get("RT:" + email);
        if (!refreshToken.equals(savedToken)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Refresh Token이 일치하지 않습니다.");
        }

        // 새로운 Access Token 발급
        String newAccessToken = tokenProvider.createToken(email);
        
        // 새 쿠키 생성 및 헤더 추가
        ResponseCookie newCookie = ResponseCookie.from("accessToken", newAccessToken)
                .domain("walrung.com")
                .path("/")
                .httpOnly(true)
                .secure(true)
                .maxAge(3600) // 1시간
                .sameSite("Lax")
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, newCookie.toString())
                .body("Token Refreshed Success");
    }

    // 인증 번호 발송
    @PostMapping("/email-request")
    public ResponseEntity<String> requestEmailAuth(@Valid @RequestBody EmailRequest request) {
        emailService.sendVerificationEmail(Objects.requireNonNull(request.getEmail()));
        return ResponseEntity.ok("인증 번호가 발송되었습니다.");
    }

    // 인증 번호 확인
    @PostMapping("/email-verify")
    public ResponseEntity<Boolean> verifyEmail(@Valid @RequestBody EmailVerifyRequest request) {
        boolean isVerified = emailService.verifyCode(request.getEmail(), request.getCode());
        if (isVerified) {
            return ResponseEntity.ok(true);
        } else {
            return ResponseEntity.badRequest().body(false);
        }
    }
    
    @PostMapping("/signup")
    public ResponseEntity<String> signup(@Valid @RequestBody SignUpRequest dto) {
        userService.register(dto.getEmail(), dto.getPassword(), dto.getNickname());
        return ResponseEntity.ok("회원가입 성공!");
    }

    @PostMapping("/login")
    public ResponseEntity<EssentialProfileResponse> login(@Valid @RequestBody LoginRequest dto, HttpServletResponse response) {
        User user = userService.login(dto.getEmail(), dto.getPassword());

        // 2. Access 및 Refresh 토큰 생성
        String accessToken = tokenProvider.createToken(user.getEmail());
        String refreshToken = tokenProvider.createRefreshToken(user.getEmail());

        if (refreshToken != null) {
             // 3. Redis에 Refresh Token 저장 (보통 14일 권장)
            redisTemplate.opsForValue().set(
                "RT:" + dto.getEmail(), 
                refreshToken, 
                14, TimeUnit.DAYS
            );
        }
        
        // 4. 쿠키 설정 (Access Token: 1시간, Refresh Token: 14일)
        ResponseCookie accessCookie = createAuthCookie("accessToken", accessToken, 3600);
        ResponseCookie refreshCookie = createAuthCookie("refreshToken", refreshToken, 3600 * 24 * 14);
                
        response.addHeader(HttpHeaders.SET_COOKIE, accessCookie.toString());
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.toString());

        return ResponseEntity.ok(userService.getUserProfile(dto.getEmail()));
    }

    @PostMapping("/logout")
    public ResponseEntity<String> logout(
        @CookieValue(value = "accessToken", required = false) String accessToken,
        @CookieValue(value = "refreshToken", required = false) String refreshToken,
        HttpServletResponse response
    ) {
        // Refresh Token에서 이메일 추출하여 Redis에서 삭제
        if (refreshToken != null && tokenProvider.validateToken(refreshToken)) {
            String email = tokenProvider.getEmail(refreshToken);
            
            // LogoutService에 accessToken과 email을 모두 전달
            if (accessToken != null) {
                logoutService.logout(accessToken, email);
            } else {
                // 만약 accessToken이 이미 만료되어 없는 경우라도 Refresh Token은 삭제해야 함
                redisTemplate.delete("RT:" + email);
            }
        }

        // 쿠키 무효화 (Max-Age 0)
        ResponseCookie deleteAccess = createAuthCookie("accessToken", "", 0);
        ResponseCookie deleteRefresh = createAuthCookie("refreshToken", "", 0);

        response.addHeader(HttpHeaders.SET_COOKIE, deleteAccess.toString());
        response.addHeader(HttpHeaders.SET_COOKIE, deleteRefresh.toString());

        return ResponseEntity.ok("로그아웃 되었습니다.");
    }

    private ResponseCookie createAuthCookie(@NonNull String name, String value, long maxAge) {
        return ResponseCookie.from(name, value)
                .domain("walrung.com")
                .path("/")
                .httpOnly(true)
                .secure(true)
                .sameSite("Lax")
                .maxAge(maxAge)
                .build();
    }

    @GetMapping("/check-nickname")
    public ResponseEntity<Boolean> checkNickname(@RequestParam String email) {
        String nickname = userService.getUserProfile(email).getNickname();
        return ResponseEntity.ok(userService.checkNickname(nickname));
    }
}
