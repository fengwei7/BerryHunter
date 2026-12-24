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

/**
 * 不可变配置快照：房间开局时绑定，整局不随配置表更新变化。
 * 同时携带解析后的强类型配置（combat/loot/affix/ai/dog_tag），供模拟层直接使用。
 */
public final class ConfigSnapshot {

    public static final String EMPTY_VERSION = "empty";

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

    public ConfigSnapshot(String version, Map<String, String> tableVersions, Map<String, String> rawTables) {
        this(version, tableVersions, rawTables, CombatConfig.defaults(), LootConfig.defaults(),
                AffixConfig.defaults(), AiConfig.defaults(), DogTagConfig.defaults(),
                MapGenerationConfig.defaults(), TraderConfig.defaults());
    }

    public ConfigSnapshot(String version, Map<String, String> tableVersions, Map<String, String> rawTables,
                          CombatConfig combatConfig, LootConfig lootConfig, AffixConfig affixConfig,
                          AiConfig aiConfig, DogTagConfig dogTagConfig,
                          MapGenerationConfig mapGenerationConfig, TraderConfig traderConfig) {
        this.version = version == null || version.isBlank() ? EMPTY_VERSION : version;
        this.tableVersions = Collections.unmodifiableMap(new LinkedHashMap<>(tableVersions));
        this.rawTables = Collections.unmodifiableMap(new LinkedHashMap<>(rawTables));
        this.combatConfig = combatConfig == null ? CombatConfig.defaults() : combatConfig;
        this.lootConfig = lootConfig == null ? LootConfig.defaults() : lootConfig;
        this.affixConfig = affixConfig == null ? AffixConfig.defaults() : affixConfig;
        this.aiConfig = aiConfig == null ? AiConfig.defaults() : aiConfig;
        this.dogTagConfig = dogTagConfig == null ? DogTagConfig.defaults() : dogTagConfig;
        this.mapGenerationConfig = mapGenerationConfig == null
                ? MapGenerationConfig.defaults() : mapGenerationConfig;
        this.traderConfig = traderConfig == null ? TraderConfig.defaults() : traderConfig;
    }

    public static ConfigSnapshot empty() {
        return new ConfigSnapshot(EMPTY_VERSION, Map.of(), Map.of());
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
