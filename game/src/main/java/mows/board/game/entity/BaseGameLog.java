package mows.board.game.entity;

import java.time.LocalDateTime;

import org.springframework.data.annotation.TypeAlias;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import mows.board.game.type.GameType;
import mows.board.game.type.LogAction;

@Document(collection = "game_logs")
@Getter @SuperBuilder
@NoArgsConstructor @AllArgsConstructor
@TypeAlias("base")
@CompoundIndex(name = "game_type_id_idx", def = "{'gameType': 1, 'gameId': 1}")
public class BaseGameLog {

    @Id
    private String id;

    private Long gameId;

    private GameType gameType;
    private String nickname;
    private LogAction action;
    private LocalDateTime timestamp;
    
    private String memo;
}
