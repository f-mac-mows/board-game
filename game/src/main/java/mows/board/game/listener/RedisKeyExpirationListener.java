package mows.board.game.listener;

import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.listener.KeyExpirationEventMessageListener;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

import mows.board.game.service.YachtService;
import mows.board.game.rummikub.RummikubService;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class RedisKeyExpirationListener extends KeyExpirationEventMessageListener {

    private final YachtService yachtService;
    private final RummikubService rummikubService;

    public RedisKeyExpirationListener(RedisMessageListenerContainer listenerContainer, 
                                      YachtService yachtService,
                                      RummikubService rummikubService) {
        super(listenerContainer);
        this.yachtService = yachtService;
        this.rummikubService = rummikubService;
    }

    @Override
    public void onMessage(@NonNull Message message, @Nullable byte[] pattern) {
        String expiredKey = message.toString();

        // 1. 야츄 다이스 타임아웃 처리
        if (expiredKey.startsWith("yacht:timer:")) {
            try {
                Long gameId = Long.parseLong(expiredKey.split(":")[2]);
                yachtService.handleTimeout(gameId);
            } catch (Exception e) {
                log.error("Yacht timeout error for key {}: {}", expiredKey, e.getMessage());
            }
        } 
        
        // 2. 루미큐브 타임아웃 처리
        else if (expiredKey.startsWith("rummikub:timer:")) {
            try {
                Long roomId = Long.parseLong(expiredKey.split(":")[2]);
                rummikubService.handleTimeout(roomId);
                log.info("Rummikub timeout processed for room: {}", roomId);
            } catch (Exception e) {
                log.error("Rummikub timeout error for key {}: {}", expiredKey, e.getMessage());
            }
        }
    }
}