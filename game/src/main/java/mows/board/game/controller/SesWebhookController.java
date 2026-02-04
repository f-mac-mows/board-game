package mows.board.game.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mows.board.game.service.EmailService;

@RestController
@RequestMapping("/api/webhooks/aws")
@RequiredArgsConstructor
@Slf4j
public class SesWebhookController {

    private final EmailService emailService;

    @PostMapping("/ses")
    public void handleSesNotification(@RequestBody String payload, 
                                    @RequestHeader(value = "x-amz-sns-message-type", required = false) String messageType) {

        try {
            ObjectMapper mapper = new ObjectMapper();
            JsonNode root = mapper.readTree(payload);

            // 2. 구독 확인 (이 주소를 브라우저에 복사해야 함)
            if ("SubscriptionConfirmation".equals(messageType)) {
                if (root.has("SubscribeURL")) {
                    String url = root.get("SubscribeURL").asText();
                    log.info("👉 [필독] AWS SNS 구독 승인 URL: {}", url);
                }
                return;
            }

            // 3. 실제 알림 (Bounce, Complaint 등)
            if ("Notification".equals(messageType)) {
                String innerMessage = root.get("Message").asText();
                JsonNode messageNode = mapper.readTree(innerMessage);
                
                // 1. eventType 또는 notificationType 중 있는 것을 사용 (SES 설정에 따라 다름)
                String type = "";
                if (messageNode.has("eventType")) {
                    type = messageNode.get("eventType").asText();
                } else if (messageNode.has("notificationType")) {
                    type = messageNode.get("notificationType").asText();
                }

                log.info("🔔 감지된 이벤트 타입: {}", type);

                if ("Bounce".equals(type)) {
                    JsonNode recipients = messageNode.get("bounce").get("bouncedRecipients");
                    for (JsonNode recipient : recipients) {
                        String email = recipient.get("emailAddress").asText();
                        log.warn("🚨 바운스 발생! 블랙리스트 등록 시도: {}", email);
                        emailService.addToBlacklist(email, "AWS_BOUNCE");
                    }
                } else if ("Complaint".equals(type)) {
                    JsonNode recipients = messageNode.get("complaint").get("complainedRecipients");
                    for (JsonNode recipient : recipients) {
                        String email = recipient.get("emailAddress").asText();
                        log.error("🚨 스팸 신고 접수! 블랙리스트 등록 시도: {}", email);
                        emailService.addToBlacklist(email, "AWS_COMPLAINT");
                    }
                }
            }
        } catch (Exception e) {
            // 에러가 나면 어떤 데이터 때문인지 로그에 남깁니다.
            log.error("❌ Webhook 처리 중 에러 발생! 데이터: {}", payload, e);
        } 
    }
}