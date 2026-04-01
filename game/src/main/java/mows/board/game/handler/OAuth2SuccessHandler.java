package mows.board.game.handler;

import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.lang.NonNull;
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

    @Value("${app.frontend-url}")
    private String frontendUrl;
    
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
        
        questService.getDailyQuests(Objects.requireNonNull(user.getId()));

        if (user.isFirstLoginToday()) {
            System.out.println("✅ 오늘 첫 로그인 확인: 퀘스트 업데이트 시도");
            questService.updateProgress(user.getId(), mows.board.game.type.TaskType.CONNECT, null, 1);
        }
        user.markLogin(); // lastLoginAt 갱신

        String accessToken = jwtTokenProvider.createToken(email);
        String refreshToken = jwtTokenProvider.createRefreshToken(email);
        
        if (refreshToken != null) {
            redisTemplate.opsForValue().set(
                "RT:" + email, 
                refreshToken, 
                14, TimeUnit.DAYS
            );
        }

        // 1. 쿠키 생성 (SameSite "None"과 Secure 설정 필수)
        // workers.dev와 api.walrung.com은 도메인이 다르므로 domain 설정을 생략하거나 
        // 각 환경에 맞게 유동적으로 처리해야 합니다.
        String cookieDomain = frontendUrl.contains("walrung.com") ? "walrung.com" : null;

        ResponseCookie accessCookie = createCookie("accessToken", accessToken, 3600, cookieDomain);
        ResponseCookie refreshCookie = createCookie("refreshToken", refreshToken, 3600 * 24 * 14, cookieDomain);

        response.addHeader(HttpHeaders.SET_COOKIE, accessCookie.toString());
        response.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.toString());

        // 2. 리다이렉트 경로 결정
        String targetUrl = user.isProfileCompleted() ? 
                           frontendUrl + "/" : 
                           frontendUrl + "/set-nickname";

        getRedirectStrategy().sendRedirect(request, response, targetUrl);
    }

    // 쿠키 생성 메서드 수정 (domain 인자 추가)
    private ResponseCookie createCookie(@NonNull String name, String value, long maxAge, String domain) {
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(name, value)
                .path("/")
                .httpOnly(true)
                .secure(true)
                .maxAge(maxAge)
                .sameSite("None"); // 크로스 도메인 간 쿠키 전송을 위해 None 권장

        // workers.dev 같은 서브도메인 공유를 위해 도메인 설정
        if (domain != null) {
            builder.domain(domain);
        }
        
        return builder.build();
    }
}
