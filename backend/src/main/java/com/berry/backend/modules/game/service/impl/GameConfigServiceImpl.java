package com.berry.backend.modules.game.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.berry.backend.modules.game.config.GameConfigParser;
import com.berry.backend.modules.game.dto.GameConfigSaveDTO;
import com.berry.backend.modules.game.entity.GameConfigVersion;
import com.berry.backend.modules.game.exception.GameErrorCode;
import com.berry.backend.modules.game.exception.GameException;
import com.berry.backend.modules.game.mapper.GameConfigVersionMapper;
import com.berry.backend.modules.game.repository.GameConfigVersionRepository;
import com.berry.backend.modules.game.service.GameConfigService;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 游戏配置表服务实现：
 * 配置唯一权威来源为 t_game_config_version；启动时解析全部核心配置到内存缓存，
 * 不存在代码内兜底默认配置，配置缺失/非法时启动失败并记录错误日志。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GameConfigServiceImpl extends ServiceImpl<GameConfigVersionMapper, GameConfigVersion> implements GameConfigService {

    private static final Set<String> REQUIRED_TABLES = Set.of(
            "combat", "loot", "affix", "ai", "dog_tag", "map_generation", "trader");

    private final GameConfigVersionRepository configRepository;
    private final ObjectMapper objectMapper;

    private volatile ConfigSnapshot cachedSnapshot;
    private volatile boolean cacheLoaded = false;

    @EventListener(ApplicationReadyEvent.class)
    public void loadCacheOnStartup() {
        if (!cacheLoaded) {
            refreshCache();
        }
    }

    @Override
    public Map<String, String> getAllVersions() {
        Map<String, String> result = new LinkedHashMap<>();
        for (GameConfigVersion item : listConfigs()) {
            result.put(item.getConfigName(), item.getConfigVersion());
        }
        return result;
    }

    @Override
    public GameConfigVersion getByName(String name) {
        GameConfigVersion config = configRepository.findByName(name);
        if (config == null) {
            throw new GameException(GameErrorCode.CONFIG_NOT_FOUND);
        }
        return config;
    }

    @Override
    public ConfigSnapshot loadSnapshot() {
        ConfigSnapshot snapshot = cachedSnapshot;
        if (snapshot == null || !cacheLoaded) {
            refreshCache();
            snapshot = cachedSnapshot;
        }
        return snapshot;
    }

    @Override
    public synchronized void refreshCache() {
        Map<String, GameConfigVersion> rows = new LinkedHashMap<>();
        List<GameConfigVersion> list = configRepository.findAll();
        if (list != null) {
            list.stream()
                    .filter(item -> item != null && item.getConfigName() != null)
                    .sorted(Comparator.comparing(GameConfigVersion::getConfigName))
                    .forEach(item -> rows.put(item.getConfigName(), item));
        }

        Map<String, String> versions = new LinkedHashMap<>();
        Map<String, String> contents = new LinkedHashMap<>();
        StringBuilder hashInput = new StringBuilder();
        for (String required : REQUIRED_TABLES) {
            GameConfigVersion item = rows.get(required);
            if (item == null || item.getContent() == null || item.getContent().isBlank()) {
                log.error("Required game config table missing or empty: {}", required);
                throw new GameException(GameErrorCode.CONFIG_NOT_FOUND);
            }
        }
        for (Map.Entry<String, GameConfigVersion> entry : rows.entrySet()) {
            GameConfigVersion item = entry.getValue();
            String content = item.getContent() == null ? "" : item.getContent();
            versions.put(entry.getKey(), item.getConfigVersion());
            contents.put(entry.getKey(), content);
            hashInput.append(entry.getKey()).append('=').append(item.getConfigVersion()).append(':')
                    .append(sha256Hex(content)).append('\n');
        }

        var combatConfig = GameConfigParser.parseCombat(parseRequired(rows, "combat"));
        var lootConfig = GameConfigParser.parseLoot(parseRequired(rows, "loot"));
        var affixConfig = GameConfigParser.parseAffix(parseRequired(rows, "affix"));
        var aiConfig = GameConfigParser.parseAi(parseRequired(rows, "ai"));
        var dogTagConfig = GameConfigParser.parseDogTag(parseRequired(rows, "dog_tag"));
        var mapGenerationConfig = GameConfigParser.parseMapGeneration(parseRequired(rows, "map_generation"));
        var traderConfig = GameConfigParser.parseTrader(parseRequired(rows, "trader"));

        String version = sha256Hex(hashInput.toString());
        cachedSnapshot = new ConfigSnapshot(version, versions, contents,
                combatConfig, lootConfig, affixConfig, aiConfig, dogTagConfig,
                mapGenerationConfig, traderConfig);
        cacheLoaded = true;
        log.info("Game config cache loaded: version={}, tables={}", version, versions.keySet());
    }

    private JsonNode parseRequired(Map<String, GameConfigVersion> rows, String name) {
        GameConfigVersion item = rows.get(name);
        try {
            return validateContent(name, item.getContent());
        } catch (GameException e) {
            log.error("Failed to parse game config table '{}': {}", name,
                    item.getContent() == null ? "empty" : "invalid content");
            throw e;
        }
    }

    @Override
    public List<GameConfigVersion> listConfigs() {
        List<GameConfigVersion> list = configRepository.findAll();
        if (list == null) {
            return List.of();
        }
        return list.stream()
                .filter(item -> item != null && item.getConfigName() != null)
                .sorted(Comparator.comparing(GameConfigVersion::getConfigName))
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public GameConfigVersion createConfig(GameConfigSaveDTO dto) {
        if (dto.getConfigName() == null || dto.getConfigName().isBlank()) {
            throw new GameException(GameErrorCode.CONFIG_INVALID);
        }
        String name = dto.getConfigName().trim();
        if (configRepository.findByName(name) != null) {
            throw new GameException(GameErrorCode.CONFIG_ALREADY_EXISTS);
        }
        validateContent(name, dto.getContent());
        GameConfigVersion entity = new GameConfigVersion();
        entity.setConfigName(name);
        entity.setConfigVersion(dto.getConfigVersion().trim());
        entity.setContent(dto.getContent());
        entity.setContentHash(sha256Hex(dto.getContent()));
        configRepository.save(entity);
        refreshCache();
        return configRepository.findByName(name);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public GameConfigVersion updateConfig(String name, GameConfigSaveDTO dto) {
        GameConfigVersion current = configRepository.findByName(name);
        if (current == null) {
            throw new GameException(GameErrorCode.CONFIG_NOT_FOUND);
        }
        validateContent(name, dto.getContent());
        current.setConfigVersion(dto.getConfigVersion().trim());
        current.setContent(dto.getContent());
        current.setContentHash(sha256Hex(dto.getContent()));
        current.setUpdateTime(LocalDateTime.now());
        configRepository.save(current);
        refreshCache();
        return configRepository.findByName(name);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteConfig(String name) {
        if (REQUIRED_TABLES.contains(name)) {
            throw new GameException(GameErrorCode.CONFIG_TABLE_REQUIRED);
        }
        GameConfigVersion current = configRepository.findByName(name);
        if (current == null) {
            throw new GameException(GameErrorCode.CONFIG_NOT_FOUND);
        }
        configRepository.deleteById(current.getId());
        refreshCache();
    }

    private JsonNode validateContent(String name, String content) {
        if (content == null || content.isBlank()) {
            throw new GameException(GameErrorCode.CONFIG_INVALID);
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(content);
        } catch (Exception e) {
            throw new GameException(GameErrorCode.CONFIG_INVALID);
        }
        try {
            switch (name) {
                case "combat" -> GameConfigParser.parseCombat(root);
                case "loot" -> GameConfigParser.parseLoot(root);
                case "affix" -> GameConfigParser.parseAffix(root);
                case "ai" -> GameConfigParser.parseAi(root);
                case "dog_tag" -> GameConfigParser.parseDogTag(root);
                case "map_generation" -> GameConfigParser.parseMapGeneration(root);
                case "trader" -> GameConfigParser.parseTrader(root);
                default -> {
                    // 非核心表的扩展配置仅校验 JSON 合法性
                }
            }
        } catch (GameException e) {
            throw e;
        } catch (Exception e) {
            throw new GameException(GameErrorCode.CONFIG_INVALID);
        }
        return root;
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest((input == null ? "" : input).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
