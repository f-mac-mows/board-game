package mows.board.game.service;

import java.util.List;
import java.util.Objects;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import mows.board.game.dto.EssentialProfileResponse;
import mows.board.game.dto.UserGameDataResponse;
import mows.board.game.dto.UserSettingRequest;
import mows.board.game.dto.UserSettingResponse;
import mows.board.game.entity.User;
import mows.board.game.entity.UserAccountStat;
import mows.board.game.entity.UserAsset;
import mows.board.game.entity.UserSetting;
import mows.board.game.entity.UserStat;
import mows.board.game.entity.UserTitle;
import mows.board.game.exception.GameException;
import mows.board.game.repository.EmailBlacklistRepository;
import mows.board.game.repository.UserAccountStatRepository;
import mows.board.game.repository.UserAssetRepository;
import mows.board.game.repository.UserRepository;
import mows.board.game.repository.UserSettingRepository;
import mows.board.game.repository.UserStatRepository;
import mows.board.game.repository.UserTitleRepository;
import mows.board.game.type.GameErrorCode;
import mows.board.game.type.GameType;
import mows.board.game.type.OAuthProvider;
import mows.board.game.type.TaskType;
import mows.board.game.type.TitleCode;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final UserAssetRepository userAssetRepository;
    private final UserStatRepository userStatRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final RedisTemplate<String, Object> redisTemplate;
    private final UserAccountStatRepository userAccountStatRepository;
    private final UserTitleRepository userTitleRepository;
    private final TitleService titleService;

    private final QuestService questService;
    
    private final EmailBlacklistRepository blacklistRepository;

    private final UserSettingRepository userSettingRepository;

    private static final String USER_ROOM_KEY = "user_at_room:";

    @Transactional
    public void register(String email, String password, String nickname) {
        if (blacklistRepository.existsByEmail(email)) {
            throw new GameException(GameErrorCode.BLACKLISTED_EMAIL, "사용할 수 없는 이메일입니다.");
        }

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
        userRepository.save(Objects.requireNonNull(user));

        initializeUserResources(user);

        titleService.grantTitle(user, TitleCode.START_DASH.name());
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
            userAssetRepository.save(Objects.requireNonNull(asset));
        }
        
        if (!userAccountStatRepository.existsByUser(user)) {
            UserAccountStat aStat = UserAccountStat.builder().user(user).build();
            userAccountStatRepository.save(Objects.requireNonNull(aStat));
        }

        for (GameType type : GameType.values()) {
            if (!userStatRepository.existsByUserAndGameType(user, type)) {
                UserStat stat = UserStat.builder()
                        .user(user)
                        .gameType(type)
                        .build();
                userStatRepository.save(Objects.requireNonNull(stat));
            }
        }

        // ✨ 4. 기본 사운드 설정 생성
        if (!userSettingRepository.existsByUser(user)) {
            UserSetting setting = UserSetting.builder()
                    .user(user)
                    .isMuted(false)
                    .volume(0.5)
                    .build();
            userSettingRepository.save(Objects.requireNonNull(setting));
        }
    }

    @Transactional
    public User login(String email, String password) {
        if (blacklistRepository.existsByEmail(email)) {
            throw new GameException(GameErrorCode.BLACKLISTED_EMAIL, "사용할 수 없는 이메일입니다.");
        }

        // 1. 이메일로 유저 찾기
        User user = userRepository.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("가입되지 않은 이메일입니다."));

        // 2. 비밀번호 일치 확인
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
        }

        if (user.isFirstLoginToday()) {
            questService.updateProgress(user.getId(), TaskType.CONNECT, null, 1);
        }
        
        user.markLogin();

        // 3. 유저 반환
        return user;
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

    public EssentialProfileResponse getUserProfile(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));

        UserAccountStat aStat = userAccountStatRepository.findByUser(user)
                .orElseThrow(() -> new IllegalArgumentException("계정 스탯이 생성되지 않은 유저입니다."));

        UserTitle activeTitle = userTitleRepository.findEquippedTitleByUserId(user.getId())
                .orElse(null);

        // Redis에서 현재 참여 중인 방 번호 가져오기
        Object roomIdObj = redisTemplate.opsForValue().get(USER_ROOM_KEY + user.getNickname());
        Long activeRoomId = (roomIdObj != null) ? Long.parseLong(roomIdObj.toString()) : null;

        return EssentialProfileResponse.of(user, aStat, activeRoomId, activeTitle);
    }

    public Boolean checkNickname(String nickname) {
        return userRepository.existsByNickname(nickname);
    }

    @Transactional
    public UserSettingResponse updateUserSetting(String email, UserSettingRequest request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));

        // 1. 기존 설정이 있으면 가져오고, 없으면 기본값으로 새로 생성
        UserSetting setting = userSettingRepository.findByUser(user)
            .orElseGet(() -> userSettingRepository.save(
                Objects.requireNonNull(UserSetting.builder().user(user).isMuted(false).volume(0.5).build())
            ));

        // 2. 값 변경
        setting.update(request.getIsMuted(), request.getVolume());

        // 3. 응답 반환
        return UserSettingResponse.from(setting);
    }

    // 정보 조회 시에도 설정을 함께 내려주고 싶다면 추가
    public UserSettingResponse getUserSetting(String email) {
        return userSettingRepository.findByUserEmail(email)
                .map(UserSettingResponse::from)
                .orElse(new UserSettingResponse(false, 0.5)); // 없으면 기본값
    }

    public UserGameDataResponse getUserData(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));
        UserAsset asset = userAssetRepository.findByUser(user)
                .orElseThrow(() -> new IllegalStateException("자산 정보가 생성되지 않은 유저입니다."));
        List<UserStat> stat = userStatRepository.findAllByUser(user)
                .orElseThrow(() -> new IllegalStateException("게임 스탯이 생성되지 않은 유저입니다."));
        return UserGameDataResponse.of(asset, stat);
    }
}
