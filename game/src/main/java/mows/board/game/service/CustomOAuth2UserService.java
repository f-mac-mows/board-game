package mows.board.game.service;

import java.util.Objects;
import java.util.UUID;

import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import mows.board.game.entity.User;
import mows.board.game.repository.UserRepository;
import mows.board.game.type.OAuthProvider;

@Service
@RequiredArgsConstructor
public class CustomOAuth2UserService extends DefaultOAuth2UserService {
    private final UserRepository userRepository;
    private final UserService userService;

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        OAuth2User oAuth2User = super.loadUser(userRequest);
        String email = oAuth2User.getAttribute("email");
        String oauthId = oAuth2User.getName();

        // 유저가 없으면 임시 가입
        userRepository.findByEmail(email)
                .orElseGet(() -> {
                    User newUser = userRepository.save(Objects.requireNonNull(User.builder()
                        .email(email)
                        .password(UUID.randomUUID().toString())
                        .nickname("TEMP_" + UUID.randomUUID().toString().substring(0, 8))
                        .oauthProvider(OAuthProvider.GOOGLE)
                        .oauthId(oauthId)
                        .isProfileCompleted(false)
                        .build()));
                    userService.initializeUserResources(newUser);
                    return newUser;
                });
        return oAuth2User;
    }
}
