package mows.board.game.service;

import java.util.Objects;
import java.util.Random;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.lang.NonNull;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import mows.board.game.entity.EmailBlacklist;
import mows.board.game.exception.GameException;
import mows.board.game.repository.EmailBlacklistRepository;
import mows.board.game.type.GameErrorCode;

@Service
@RequiredArgsConstructor
public class EmailService {
    private final JavaMailSender mailSender;
    private final RedisTemplate<String, Object> redisTemplate;
    private final EmailBlacklistRepository blacklistRepository;

    private static final String AUTH_PREFIX = "email_auth:";

    @Value("${app.ses.configuration-set}")
    private String configSet;

    
    public void sendVerificationEmail(@NonNull String email) {
        if (blacklistRepository.existsByEmail(email)) {
            throw new GameException(GameErrorCode.BLACKLISTED_EMAIL, "사용할 수 없는 이메일입니다.");
        }

        String code = String.format("%06d", new Random().nextInt(1000000));

        // Redis에 5분간 인증코드 저장
        redisTemplate.opsForValue().set(AUTH_PREFIX + email, Objects.requireNonNull(code), 5, TimeUnit.MINUTES);
        
        
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom("no-reply@walrung.com", "왈렁 온라인");
            helper.setTo(email);
            helper.setSubject("[Walrung] 인증 번호");
            helper.setText("인증 번호: " + code);
            message.addHeader("X-SES-CONFIGURATION-SET", configSet);
            
            mailSender.send(message);
        } catch (Exception e) {
            System.err.println("메일 발송 실패 원인: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public boolean verifyCode(String email, String code) {
        String savedCode = (String) redisTemplate.opsForValue().get(AUTH_PREFIX + email);
        return code.equals(savedCode);
    }

    public void addToBlacklist(String email, String reason) {
        if (!blacklistRepository.existsByEmail(email)) {
            blacklistRepository.save(Objects.requireNonNull(EmailBlacklist.builder().email(email).reason(reason).build()));
        }
    }
}
