package mows.board.game.service;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import mows.board.game.config.JwtTokenProvider;
import mows.board.game.dto.UserProfileResponse;
import mows.board.game.entity.User;
import mows.board.game.entity.UserAsset;
import mows.board.game.entity.UserStat;
import mows.board.game.repository.UserAssetRepository;
import mows.board.game.repository.UserRepository;
import mows.board.game.repository.UserStatRepository;
import mows.board.game.type.GameType;
import mows.board.game.type.OAuthProvider;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final UserAssetRepository userAssetRepository;
    private final UserStatRepository userStatRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final RedisTemplate<String, Object> redisTemplate;

    private static final String USER_ROOM_KEY = "user_at_room:";

    @Transactional
    public void register(String email, String password, String nickname) {
        // 길이 검증
        if (email.length() > 50 || nickname.length() > 16 || password.length() > 20) {
            throw new IllegalArgumentException("입력 값이 허용 범위를 초과했습니다.");
        }

        // 닉네임 중복 확인
        if (userRepository.existsByNickname(nickname)) {
            throw new IllegalArgumentException("이미 사용 중인 닉네임입니다");
        }
        
        // 1. 중복 가입 확인
        if (userRepository.findByEmail(email).isPresent()) {
            throw new RuntimeException("이미 존재하는 이메일입니다.");
        }

        // 2. 유저 저장
        User user = User.builder()
                .email(email)
                .password(passwordEncoder.encode(password))
                .nickname(nickname)
                .isProfileCompleted(true)
                .oauthProvider(OAuthProvider.LOCAL)
                .build();
        userRepository.save(user);

        initializeUserResources(user);
    }

    @Transactional
    public void initializeUserResources(User user) {
        // 1. 혹시나 동시에 두 번 호출될 경우를 대비해 한 번 더 체크
        if (!userAssetRepository.existsByUser(user)) {
            UserAsset asset = UserAsset.builder()
                    .user(user)
                    .gold(1000L)
                    .point(0L)
                    .build();
            userAssetRepository.save(asset);
        }

        for (GameType type : GameType.values()) {
            if (!userStatRepository.existsByUserAndGameType(user, type)) {
                UserStat stat = UserStat.builder()
                        .user(user)
                        .gameType(type)
                        .build();
                userStatRepository.save(stat);
            }
        }
    }

    public String login(String email, String password) {
        // 1. 이메일로 유저 찾기
        User user = userRepository.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("가입되지 않은 이메일입니다."));

        // 2. 비밀번호 일치 확인
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
        }

        // 3. 토큰 생성 및 반환
        return jwtTokenProvider.createToken(user.getEmail());
    }

    @Transactional
    public void completeProfile(String email, String nickname) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));

        if (user.isProfileCompleted()) {
            throw new IllegalStateException("이미 프로필 설정이 완료된 사용자입니다.");
        }

        if (userRepository.existsByNickname(nickname)) {
            throw new IllegalArgumentException("이미 사용 중인 닉네임입니다.");
        }

        // 1. 닉네임 설정 및 완료 플래그 변경
        user.updateNickname(nickname);
        user.setProfileCompleted(true);
        
        // 2. 닉네임이 생겼을 때 비로소 게임에 필요한 자원들을 생성해줌
        initializeUserResources(user);
    }

    public UserProfileResponse getUserProfile(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));

        UserAsset asset = userAssetRepository.findByUser(user)
                .orElseThrow(() -> new IllegalStateException("자산 정보가 생성되지 않은 유저입니다."));
        UserStat yachtStat = userStatRepository.findByUserAndGameType(user, GameType.YACHT)
                .orElseThrow(() -> new IllegalStateException("게임 스탯이 생성되지 않은 유저입니다."));

        // Redis에서 현재 참여 중인 방 번호 가져오기
        Object roomIdObj = redisTemplate.opsForValue().get(USER_ROOM_KEY + user.getNickname());
        Long activeRoomId = (roomIdObj != null) ? Long.parseLong(roomIdObj.toString()) : null;

        return UserProfileResponse.of(user, asset, yachtStat, activeRoomId);
    }

    public Boolean checkNickname(String nickname) {
        return userRepository.existsByNickname(nickname);
    }
}
