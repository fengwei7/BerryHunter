package com.berry.backend.modules.game.config;

import com.berry.backend.modules.game.entity.GameConfigVersion;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import com.berry.backend.modules.game.simulation.map.MapGenerator;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 测试配置夹具：直接解析真实 Flyway seed 脚本 V2__game_config_seed.sql，
 * 保证测试与线上 DB 配置同源，不再在测试中复制一份默认配置。
 */
public final class TestGameConfig {

    private static final ObjectMapper MAPPER = JsonMapper.builder().build();
    private static final Pattern BLOCK = Pattern.compile(
            "\\('([^']+)',\\s*'([^']+)',\\s*NULL,\\s*\\$config\\$\\s*(\\{.*?})\\s*\\$config\\$",
            Pattern.DOTALL);
    private static List<GameConfigVersion> rows;
    private static ConfigSnapshot snapshot;

    private TestGameConfig() {
    }

    public static synchronized ConfigSnapshot snapshot() {
        ensureLoaded();
        return snapshot;
    }

    public static synchronized List<GameConfigVersion> rows() {
        ensureLoaded();
        List<GameConfigVersion> copies = new ArrayList<>();
        for (GameConfigVersion src : rows) {
            GameConfigVersion copy = new GameConfigVersion();
            copy.setConfigName(src.getConfigName());
            copy.setConfigVersion(src.getConfigVersion());
            copy.setContent(src.getContent());
            copy.setContentHash(src.getContentHash());
            copies.add(copy);
        }
        return copies;
    }

    public static MapGenerator mapGenerator() {
        return new MapGenerator(snapshot().mapGenerationConfig());
    }

    private static void ensureLoaded() {
        if (snapshot != null) {
            return;
        }
        try {
            String sql = new ClassPathResource("db/migration/V2__game_config_seed.sql")
                    .getContentAsString(StandardCharsets.UTF_8);
            Matcher matcher = BLOCK.matcher(sql);
            rows = new ArrayList<>();
            while (matcher.find()) {
                GameConfigVersion row = new GameConfigVersion();
                row.setConfigName(matcher.group(1));
                row.setConfigVersion(matcher.group(2));
                row.setContent(matcher.group(3).trim());
                rows.add(row);
            }
            Map<String, GameConfigVersion> byName = new LinkedHashMap<>();
            for (GameConfigVersion row : rows) {
                byName.put(row.getConfigName(), row);
            }
            ConfigSnapshot built = buildSnapshot(byName);
            snapshot = built;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load test game config fixture", e);
        }
    }

    private static ConfigSnapshot buildSnapshot(Map<String, GameConfigVersion> byName) {
        Map<String, String> versions = new TreeMap<>();
        Map<String, String> contents = new LinkedHashMap<>();
        byName.forEach((k, v) -> {
            versions.put(k, v.getConfigVersion());
            contents.put(k, v.getContent());
        });
        try {
            JsonNode combat = MAPPER.readTree(byName.get("combat").getContent());
            JsonNode loot = MAPPER.readTree(byName.get("loot").getContent());
            JsonNode affix = MAPPER.readTree(byName.get("affix").getContent());
            JsonNode ai = MAPPER.readTree(byName.get("ai").getContent());
            JsonNode dogTag = MAPPER.readTree(byName.get("dog_tag").getContent());
            JsonNode mapGen = MAPPER.readTree(byName.get("map_generation").getContent());
            JsonNode trader = MAPPER.readTree(byName.get("trader").getContent());
            return new ConfigSnapshot("test-seed", versions, contents,
                    GameConfigParser.parseCombat(combat),
                    GameConfigParser.parseLoot(loot),
                    GameConfigParser.parseAffix(affix),
                    GameConfigParser.parseAi(ai),
                    GameConfigParser.parseDogTag(dogTag),
                    GameConfigParser.parseMapGeneration(mapGen),
                    GameConfigParser.parseTrader(trader));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse test game config fixture", e);
        }
    }
}
