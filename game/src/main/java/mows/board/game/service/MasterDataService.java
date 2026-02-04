package mows.board.game.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import mows.board.game.entity.GameMaster;
import mows.board.game.entity.LevelMaster;
import mows.board.game.repository.GameMasterRepository;
import mows.board.game.repository.LevelMasterRepository;
import mows.board.game.type.GameType;
import mows.board.game.type.LevelType;

@Service
@RequiredArgsConstructor
public class MasterDataService {
    private final LevelMasterRepository levelRepository;
    private final GameMasterRepository gameRepository;

    private List<LevelMaster> accountLevelTable;
    private List<LevelMaster> gameLevelTable;
    private Map<GameType, GameMaster> gameSettings;
    
    @PostConstruct
    public void reload() {
        this.accountLevelTable = levelRepository.findByLevelTypeOrderByLevelAsc(LevelType.ACCOUNT);
        this.gameLevelTable = levelRepository.findByLevelTypeOrderByLevelAsc(LevelType.GAME);
        this.gameSettings = gameRepository.findAll().stream()
            .collect(Collectors.toMap(GameMaster::getGameType, gm -> gm));
    }

    public List<LevelMaster> getAccountLevelTable() { return accountLevelTable; }
    public List<LevelMaster> getGameLevelTable() { return gameLevelTable; }
    public GameMaster getGameSetting(GameType type) { return gameSettings.get(type); }
}
