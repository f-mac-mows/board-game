package mows.board.game.entity;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.annotation.Id;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Document(collection = "yacht_game_logs")
@Getter @Builder
@NoArgsConstructor @AllArgsConstructor
public class YachtGameLog {
    @Id
    private String id;
    private Long gameId;
    private String nickname;
    private String action;
    private String category;
    private List<Integer> diceValues;
    private LocalDateTime timestamp;
}
