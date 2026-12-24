package com.berry.backend.modules.game.simulation.config;

import com.berry.backend.modules.game.simulation.affix.AffixConfig;
import com.berry.backend.modules.game.simulation.ai.AiConfig;
import com.berry.backend.modules.game.simulation.combat.CombatConfig;
import com.berry.backend.modules.game.simulation.dogtag.DogTagConfig;
import com.berry.backend.modules.game.simulation.item.LootConfig;
import com.berry.backend.modules.game.simulation.map.MapGenerationConfig;
import com.berry.backend.modules.game.simulation.trader.TraderConfig;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 不可变配置快照：由 GameConfigServiceImpl 从 t_game_config_version 加载解析后创建，
 * 房间开局绑定，整局不随配置更新变化。不存在代码内兜底默认配置。
 */
public final class ConfigSnapshot {

    private final String version;
    private final Map<String, String> tableVersions;
    private final Map<String, String> rawTables;
    private final CombatConfig combatConfig;
    private final LootConfig lootConfig;
    private final AffixConfig affixConfig;
    private final AiConfig aiConfig;
    private final DogTagConfig dogTagConfig;
    private final MapGenerationConfig mapGenerationConfig;
    private final TraderConfig traderConfig;

    public ConfigSnapshot(String version, Map<String, String> tableVersions, Map<String, String> rawTables,
                          CombatConfig combatConfig, LootConfig lootConfig, AffixConfig affixConfig,
                          AiConfig aiConfig, DogTagConfig dogTagConfig,
                          MapGenerationConfig mapGenerationConfig, TraderConfig traderConfig) {
        if (version == null || version.isBlank()) {
            throw new IllegalArgumentException("ConfigSnapshot version must not be blank");
        }
        this.version = version;
        this.tableVersions = Collections.unmodifiableMap(new LinkedHashMap<>(tableVersions));
        this.rawTables = Collections.unmodifiableMap(new LinkedHashMap<>(rawTables));
        this.combatConfig = Objects.requireNonNull(combatConfig, "combatConfig");
        this.lootConfig = Objects.requireNonNull(lootConfig, "lootConfig");
        this.affixConfig = Objects.requireNonNull(affixConfig, "affixConfig");
        this.aiConfig = Objects.requireNonNull(aiConfig, "aiConfig");
        this.dogTagConfig = Objects.requireNonNull(dogTagConfig, "dogTagConfig");
        this.mapGenerationConfig = Objects.requireNonNull(mapGenerationConfig, "mapGenerationConfig");
        this.traderConfig = Objects.requireNonNull(traderConfig, "traderConfig");
    }

    public String version() {
        return version;
    }

    public Map<String, String> tableVersions() {
        return tableVersions;
    }

    public Map<String, String> rawTables() {
        return rawTables;
    }

    public String rawTable(String name) {
        return rawTables.get(name);
    }

    public String tableVersion(String name) {
        return tableVersions.get(name);
    }

    public CombatConfig combatConfig() {
        return combatConfig;
    }

    public LootConfig lootConfig() {
        return lootConfig;
    }

    public AffixConfig affixConfig() {
        return affixConfig;
    }

    public AiConfig aiConfig() {
        return aiConfig;
    }

    public DogTagConfig dogTagConfig() {
        return dogTagConfig;
    }

    public MapGenerationConfig mapGenerationConfig() {
        return mapGenerationConfig;
    }

    public TraderConfig traderConfig() {
        return traderConfig;
    }
}
