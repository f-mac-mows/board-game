package mows.board.game.handler;

import java.io.IOException;

import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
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

@Component
@RequiredArgsConstructor
public class OAuth2SuccessHandler extends SimpleUrlAuthenticationSuccessHandler {
    private final JwtTokenProvider jwtTokenProvider;
    private final UserRepository userRepository;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        OAuth2User oAuth2User = (OAuth2User) authentication.getPrincipal();
        String email = oAuth2User.getAttribute("email");

        User user = userRepository.findByEmail(email).orElseThrow();
        
        String token = jwtTokenProvider.createToken(email);
        
        // HttpOnly 쿠키 생성
        ResponseCookie cookie = ResponseCookie.from("accessToken", token)
                                            .domain("test.com")
                                            .path("/")
                                            .httpOnly(true)
                                            .secure(false)
                                            .maxAge(3600)
                                            .sameSite("Lax")
                                            .build();

        // 응답 헤더에 쿠키 추가
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());

        // URL은 토큰 없이 리다이렉트
        String targetUrl;
        if (user.isProfileCompleted()) {
            targetUrl = "http://mows-game-front.test.com:3000/";
        } else {
            targetUrl = "http://mows-game-front.test.com:3000/set-nickname";
        }

        getRedirectStrategy().sendRedirect(request, response, targetUrl);
    }
}
