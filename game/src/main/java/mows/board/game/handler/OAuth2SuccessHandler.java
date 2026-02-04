package mows.board.game.handler;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import mows.board.game.config.JwtTokenProvider;
import mows.board.game.entity.User;
import mows.board.game.repository.UserRepository;
import mows.board.game.service.QuestService;

@Component
@RequiredArgsConstructor
public class OAuth2SuccessHandler extends SimpleUrlAuthenticationSuccessHandler {
    private final JwtTokenProvider jwtTokenProvider;
    private final UserRepository userRepository;
    private final RedisTemplate<String, Object> redisTemplate;
    private final QuestService questService;

    @Override
    @Transactional
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        OAuth2User oAuth2User = (OAuth2User) authentication.getPrincipal();
        String email = oAuth2User.getAttribute("email");

        User user = userRepository.findByEmail(email).orElseThrow();
        
        questService.getDailyQuests(user.getId());

        if (user.isFirstLoginToday()) {
            System.out.println("✅ 오늘 첫 로그인 확인: 퀘스트 업데이트 시도");
            questService.updateProgress(user.getId(), mows.board.game.type.TaskType.CONNECT, null, 1);
        }
        user.markLogin(); // lastLoginAt 갱신

        String accessToken = jwtTokenProvider.createToken(email);
        String refreshToken = jwtTokenProvider.createRefreshToken(email);
        
        redisTemplate.opsForValue().set(
            "RT:" + email, 
            refreshToken, 
            14, TimeUnit.DAYS
        );

        // Access Token 쿠키 (기존과 동일)
        ResponseCookie accessCookie = createCookie("accessToken", accessToken, 3600);
        // Refresh Token 쿠키 (추가 - 보안을 위해 만료 시간을 길게)
        ResponseCookie refreshCookie = createCookie("refreshToken", refreshToken, 3600 * 24 * 14);

        response.addHeader(HttpHeaders.SET_COOKIE, accessCookie.toString());
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.toString());

        // URL은 토큰 없이 리다이렉트
        String targetUrl;
        if (user.isProfileCompleted()) {
            targetUrl = "https://walrung.com/";
        } else {
            targetUrl = "https://walrung.com/set-nickname";
        }

        getRedirectStrategy().sendRedirect(request, response, targetUrl);
    }

    private ResponseCookie createCookie(String name, String value, long maxAge) {
        return ResponseCookie.from(name, value)
                .domain("walrung.com")
                .path("/")
                .httpOnly(true)
                .secure(true)
                .maxAge(maxAge)
                .sameSite("Lax")
                .build();
    }
}
