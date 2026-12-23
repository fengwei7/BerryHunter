package com.berry.backend.modules.game.simulation.config;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 不可变配置快照：房间开局时绑定，整局不随热更新变化。
 */
public final class ConfigSnapshot {

    public static final String EMPTY_VERSION = "empty";

    private final String version;
    private final Map<String, String> tableVersions;
    private final Map<String, String> rawTables;

    public ConfigSnapshot(String version, Map<String, String> tableVersions, Map<String, String> rawTables) {
        this.version = version == null || version.isBlank() ? EMPTY_VERSION : version;
        this.tableVersions = Collections.unmodifiableMap(new LinkedHashMap<>(tableVersions));
        this.rawTables = Collections.unmodifiableMap(new LinkedHashMap<>(rawTables));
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
}
