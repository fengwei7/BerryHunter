package com.berry.backend.modules.game.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.berry.backend.modules.game.config.GameConfigParser;
import com.berry.backend.modules.game.entity.GameConfigVersion;
import com.berry.backend.modules.game.exception.GameErrorCode;
import com.berry.backend.modules.game.exception.GameException;
import com.berry.backend.modules.game.mapper.GameConfigVersionMapper;
import com.berry.backend.modules.game.repository.GameConfigVersionRepository;
import com.berry.backend.modules.game.service.GameConfigService;
import com.berry.backend.modules.game.simulation.affix.AffixConfig;
import com.berry.backend.modules.game.simulation.ai.AiConfig;
import com.berry.backend.modules.game.simulation.combat.CombatConfig;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import com.berry.backend.modules.game.simulation.dogtag.DogTagConfig;
import com.berry.backend.modules.game.simulation.item.LootConfig;
import com.berry.backend.modules.game.simulation.map.MapGenerationConfig;
import com.berry.backend.modules.game.simulation.trader.TraderConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 游戏配置表服务实现：
 * 启动后从 t_game_config_version 加载全部配置表并解析到内存缓存（ConfigSnapshot），
 * 房间开局直接绑定该缓存快照，整局不随配置表变化。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GameConfigServiceImpl extends ServiceImpl<GameConfigVersionMapper, GameConfigVersion> implements GameConfigService {

    private final GameConfigVersionRepository configRepository;
    private final ObjectMapper objectMapper;

    private volatile ConfigSnapshot cachedSnapshot = ConfigSnapshot.empty();
    private volatile boolean cacheLoaded = false;

    @EventListener(ApplicationReadyEvent.class)
    public void loadCacheOnStartup() {
        if (!cacheLoaded) {
            refreshCache();
        }
    }

    @Override
    public Map<String, String> getAllVersions() {
        List<GameConfigVersion> list = configRepository.findAll();
        Map<String, String> result = new LinkedHashMap<>();
        if (list != null) {
            list.stream()
                    .filter(item -> item != null && item.getConfigName() != null)
                    .sorted(Comparator.comparing(GameConfigVersion::getConfigName))
                    .forEach(item -> result.put(item.getConfigName(), item.getConfigVersion()));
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
        if (!cacheLoaded) {
            refreshCache();
        }
        return cachedSnapshot;
    }

    /**
     * 重新从数据库加载并解析全部配置表到缓存（启动时调用；也可用于手动刷新）。
     */
    @Override
    public synchronized void refreshCache() {
        CombatConfig combatConfig = CombatConfig.defaults();
        LootConfig lootConfig = LootConfig.defaults();
        AffixConfig affixConfig = AffixConfig.defaults();
        AiConfig aiConfig = AiConfig.defaults();
        DogTagConfig dogTagConfig = DogTagConfig.defaults();
        MapGenerationConfig mapGenerationConfig = MapGenerationConfig.defaults();
        TraderConfig traderConfig = TraderConfig.defaults();

        Map<String, String> versions = new LinkedHashMap<>();
        Map<String, String> contents = new LinkedHashMap<>();
        StringBuilder hashInput = new StringBuilder();
        List<GameConfigVersion> list = configRepository.findAll();
        if (list != null) {
            list.stream()
                    .filter(item -> item != null && item.getConfigName() != null)
                    .sorted(Comparator.comparing(GameConfigVersion::getConfigName))
                    .forEach(item -> {
                        String name = item.getConfigName();
                        String content = item.getContent();
                        versions.put(name, item.getConfigVersion() == null ? "" : item.getConfigVersion());
                        contents.put(name, content);
                    });
        }
        for (Map.Entry<String, String> entry : contents.entrySet()) {
            String name = entry.getKey();
            String content = entry.getValue();
            hashInput.append(name).append('=').append(versions.get(name)).append(':')
                    .append(sha256Hex(content == null ? "" : content)).append('\n');
            if (content == null || content.isBlank()) {
                log.warn("Game config table '{}' is empty, using default", name);
                continue;
            }
            try {
                JsonNode root = objectMapper.readTree(content);
                switch (name) {
                    case "combat" -> combatConfig = GameConfigParser.parseCombat(root);
                    case "loot" -> lootConfig = GameConfigParser.parseLoot(root);
                    case "affix" -> affixConfig = GameConfigParser.parseAffix(root);
                    case "ai" -> aiConfig = GameConfigParser.parseAi(root);
                    case "dog_tag" -> dogTagConfig = GameConfigParser.parseDogTag(root);
                    case "map_generation" -> mapGenerationConfig = GameConfigParser.parseMapGeneration(root);
                    case "trader" -> traderConfig = GameConfigParser.parseTrader(root);
                    default -> log.debug("Unknown game config table '{}', kept as raw data", name);
                }
            } catch (Exception e) {
                log.error("Failed to parse game config table '{}', falling back to defaults", name, e);
            }
        }
        String version = versions.isEmpty() ? ConfigSnapshot.EMPTY_VERSION : sha256Hex(hashInput.toString());
        cachedSnapshot = new ConfigSnapshot(version, versions, contents,
                combatConfig, lootConfig, affixConfig, aiConfig, dogTagConfig, mapGenerationConfig, traderConfig);
        cacheLoaded = true;
        log.info("Game config cache loaded: version={}, tables={}", version, versions.keySet());
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
