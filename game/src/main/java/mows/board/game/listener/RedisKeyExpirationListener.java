package mows.board.game.listener;

import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.listener.KeyExpirationEventMessageListener;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.stereotype.Component;

import mows.board.game.service.YachtService;

@Component
public class RedisKeyExpirationListener extends KeyExpirationEventMessageListener {

    private final YachtService yachtService;

    public RedisKeyExpirationListener(RedisMessageListenerContainer listenerContainer, YachtService yachtService) {
        super(listenerContainer);
        this.yachtService = yachtService;
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        String expiredKey = message.toString();

        if (expiredKey.startsWith("yacht:timer:")) {
            Long gameId = Long.parseLong(expiredKey.split(":")[2]);
            yachtService.handleTimeout(gameId);
        }
    }
}
