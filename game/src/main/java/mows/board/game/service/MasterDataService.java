package mows.board.game.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.lang.NonNull;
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

    // ✨ 데이터가 없을 경우를 대비한 안전한 조회 로직
    public GameMaster getGameSetting(@NonNull GameType type) {
        GameMaster setting = gameSettings.get(type);
        if (setting == null) {
            // 메모리에 없으면 DB에서 다시 찾고 캐시 업데이트
            return gameRepository.findById(type).map(gm -> {
                gameSettings.put(type, gm);
                return gm;
            }).orElse(null); 
        }
        return setting;
    }

    public List<LevelMaster> getAccountLevelTable() { 
        if (accountLevelTable == null || accountLevelTable.isEmpty()) reload();
        return accountLevelTable; 
    }
    
    public List<LevelMaster> getGameLevelTable() { 
        if (gameLevelTable == null || gameLevelTable.isEmpty()) reload();
        return gameLevelTable; 
    }
}