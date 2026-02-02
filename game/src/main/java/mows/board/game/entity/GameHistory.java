package mows.board.game.entity;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.data.mongodb.core.mapping.Document;

import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mows.board.game.type.GameType;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "game_histories")
@Builder
public class GameHistory {

    @Id
    private String id;
    private GameType gameType;
    private List<Long> playerIds;
    private Long winnerId;
    private Map<String, Object> gameDetail;
    
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
