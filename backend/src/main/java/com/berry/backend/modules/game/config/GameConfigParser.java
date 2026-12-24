package com.berry.backend.modules.game.config;

import com.berry.backend.modules.game.simulation.affix.AffixConfig;
import com.berry.backend.modules.game.simulation.affix.AffixDefinition;
import com.berry.backend.modules.game.simulation.affix.AffixSlot;
import com.berry.backend.modules.game.simulation.affix.AffixStatRoll;
import com.berry.backend.modules.game.simulation.affix.AffixTier;
import com.berry.backend.modules.game.simulation.ai.AiConfig;
import com.berry.backend.modules.game.simulation.combat.AmmoConfig;
import com.berry.backend.modules.game.simulation.combat.ArmorConfig;
import com.berry.backend.modules.game.simulation.combat.CombatConfig;
import com.berry.backend.modules.game.simulation.combat.ExplosionConfig;
import com.berry.backend.modules.game.simulation.combat.Limb;
import com.berry.backend.modules.game.simulation.combat.WeaponConfig;
import com.berry.backend.modules.game.simulation.combat.WeaponModConfig;
import com.berry.backend.modules.game.simulation.component.AiRank;
import com.berry.backend.modules.game.simulation.dogtag.DogTagConfig;
import com.berry.backend.modules.game.simulation.item.ItemCategory;
import com.berry.backend.modules.game.simulation.item.ItemDefinition;
import com.berry.backend.modules.game.simulation.item.LootConfig;
import com.berry.backend.modules.game.simulation.item.LootTableEntry;
import com.berry.backend.modules.game.simulation.map.ChunkRole;
import com.berry.backend.modules.game.simulation.map.ChunkTemplateConfig;
import com.berry.backend.modules.game.simulation.map.ChunkTemplateConfig.AiSpawnSpec;
import com.berry.backend.modules.game.simulation.map.ChunkTemplateConfig.LadderSpec;
import com.berry.backend.modules.game.simulation.map.ChunkTemplateConfig.LootAnchorSpec;
import com.berry.backend.modules.game.simulation.map.ChunkTemplateConfig.PlatformSpec;
import com.berry.backend.modules.game.simulation.map.MapGenerationConfig;
import com.berry.backend.modules.game.simulation.map.MapTemplateConfig;
import com.berry.backend.modules.game.simulation.map.PortSide;
import com.berry.backend.modules.game.simulation.world.TileType;
import com.berry.backend.modules.game.simulation.stat.ModifierOp;
import com.berry.backend.modules.game.simulation.stat.StatKey;
import com.berry.backend.modules.game.simulation.trader.TraderConfig;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 配置表 JSON -> 模拟层强类型配置解析器。
 * 配置缺失/格式错误时由 GameConfigServiceImpl 回退到 defaults() 并记录错误日志。
 */
public final class GameConfigParser {

    private GameConfigParser() {
    }

    public static CombatConfig parseCombat(JsonNode root) {
        List<String> defaultLoadout = stringList(required(root, "defaultLoadout"));
        Map<String, WeaponConfig> weapons = new LinkedHashMap<>();
        for (Map.Entry<String, JsonNode> entry : required(root, "weapons").properties()) {
            String id = entry.getKey();
            JsonNode node = entry.getValue();
            weapons.put(id, new WeaponConfig(
                    id,
                    text(node, "name"),
                    intField(node, "damage"),
                    doubleField(node, "fireRateRpm"),
                    intField(node, "magazineSize"),
                    intField(node, "reserveAmmo"),
                    intField(node, "reloadTicks"),
                    doubleField(node, "spreadDegrees"),
                    doubleField(node, "spreadPerShotDegrees"),
                    doubleField(node, "maxSpreadDegrees"),
                    doubleField(node, "recoilPerShotDegrees"),
                    doubleField(node, "maxRecoilDegrees"),
                    intField(node, "recoilRecoveryTicks"),
                    text(node, "ammoId"),
                    intField(node, "maxDurability"),
                    doubleField(node, "durabilityLossPerShot"),
                    doubleField(node, "wornPenalty"),
                    doubleField(node, "repairCostPerPoint")));
        }
        if (weapons.isEmpty()) {
            throw new IllegalArgumentException("combat.weapons must not be empty");
        }
        Map<String, AmmoConfig> ammos = new LinkedHashMap<>();
        for (Map.Entry<String, JsonNode> entry : required(root, "ammos").properties()) {
            String id = entry.getKey();
            JsonNode node = entry.getValue();
            ammos.put(id, new AmmoConfig(
                    id,
                    text(node, "name"),
                    text(node, "caliber"),
                    doubleField(node, "velocity"),
                    doubleField(node, "gravity"),
                    doubleField(node, "damageMultiplier"),
                    doubleField(node, "penetration"),
                    doubleField(node, "armorDamageMultiplier"),
                    doubleField(node, "fragmentationChance"),
                    doubleField(node, "fragmentationDamageMultiplier"),
                    doubleField(node, "spreadModifier"),
                    doubleField(node, "recoilModifier"),
                    doubleField(node, "noiseMultiplier"),
                    doubleField(node, "maxRange"),
                    doubleField(node, "falloffStart"),
                    doubleField(node, "falloffPerUnit"),
                    doubleField(node, "damageDecayPerPenetration"),
                    text(node, "description")));
        }
        if (ammos.isEmpty()) {
            throw new IllegalArgumentException("combat.ammos must not be empty");
        }
        Map<Limb, Double> limbMultipliers = new EnumMap<>(Limb.class);
        for (Map.Entry<String, JsonNode> entry : required(root, "limbMultipliers").properties()) {
            limbMultipliers.put(Limb.valueOf(entry.getKey()), number(entry.getValue(), "limbMultipliers"));
        }
        Map<String, ArmorConfig> armors = new LinkedHashMap<>();
        JsonNode armorsNode = root.path("armors");
        if (armorsNode.isObject()) {
            for (Map.Entry<String, JsonNode> entry : armorsNode.properties()) {
                String id = entry.getKey();
                JsonNode node = entry.getValue();
                armors.put(id, new ArmorConfig(
                        id,
                        text(node, "name"),
                        intField(node, "armorClass"),
                        intField(node, "maxDurability"),
                        boolField(node, "headProtection"),
                        boolField(node, "torsoProtection"),
                        doubleField(node, "repairCostPerPoint")));
            }
        }
        Map<String, WeaponModConfig> mods = new LinkedHashMap<>();
        JsonNode modsNode = root.path("mods");
        if (modsNode.isObject()) {
            for (Map.Entry<String, JsonNode> entry : modsNode.properties()) {
                String id = entry.getKey();
                JsonNode node = entry.getValue();
                mods.put(id, new WeaponModConfig(
                        id,
                        text(node, "name"),
                        text(node, "description"),
                        text(node, "slot"),
                        new LinkedHashSet<>(stringList(required(node, "allowedWeapons"))),
                        intField(node, "costRubles"),
                        intField(node, "damageDelta"),
                        intField(node, "magazineSizeDelta"),
                        intField(node, "reloadTicksDelta"),
                        doubleField(node, "spreadDegreesDelta"),
                        doubleField(node, "spreadPerShotDegreesDelta"),
                        doubleField(node, "maxSpreadDegreesDelta"),
                        doubleField(node, "recoilPerShotDegreesDelta"),
                        doubleField(node, "maxRecoilDegreesDelta")));
            }
        }
        JsonNode explosionNode = required(root, "explosion");
        ExplosionConfig explosion = new ExplosionConfig(
                doubleField(explosionNode, "radius"),
                intField(explosionNode, "damage"),
                intField(explosionNode, "fragmentCount"),
                intField(explosionNode, "fragmentDamage"),
                doubleField(explosionNode, "fragmentSpeed"),
                doubleField(explosionNode, "fragmentPenetration"),
                intField(explosionNode, "fuseTicks"),
                doubleField(explosionNode, "throwSpeed"),
                doubleField(explosionNode, "gravity"),
                doubleField(explosionNode, "bounceDamping"),
                doubleField(explosionNode, "knockback"),
                doubleField(explosionNode, "occludedDamageFactor"),
                doubleField(explosionNode, "fragmentSpreadDegrees"));
        if (defaultLoadout.isEmpty()) {
            throw new IllegalArgumentException("combat.defaultLoadout must not be empty");
        }
        for (String weaponId : defaultLoadout) {
            if (!weapons.containsKey(weaponId)) {
                throw new IllegalArgumentException("combat.defaultLoadout references unknown weapon: " + weaponId);
            }
        }
        for (WeaponConfig weapon : weapons.values()) {
            if (!ammos.containsKey(weapon.ammoId())) {
                throw new IllegalArgumentException("weapon " + weapon.id() + " references unknown ammo: " + weapon.ammoId());
            }
        }
        return new CombatConfig(weapons, ammos, limbMultipliers, explosion, defaultLoadout, mods, armors,
                doubleField(root, "armorPenetrationPerRating"),
                doubleField(root, "armorBluntDamageFactor"),
                doubleField(root, "armorDurabilityLossFactor"));
    }

    public static LootConfig parseLoot(JsonNode root) {
        Map<String, ItemDefinition> items = new LinkedHashMap<>();
        for (Map.Entry<String, JsonNode> entry : required(root, "items").properties()) {
            String id = entry.getKey();
            JsonNode node = entry.getValue();
            items.put(id, new ItemDefinition(
                    id,
                    text(node, "name"),
                    ItemCategory.valueOf(text(node, "category")),
                    doubleField(node, "weight"),
                    intField(node, "gridWidth"),
                    intField(node, "gridHeight"),
                    new LinkedHashSet<>(stringList(required(node, "tags"))),
                    intField(node, "maxAffixes"),
                    text(node, "lootTableId"),
                    intFieldOrDefault(node, "healAmount", 0),
                    intFieldOrDefault(node, "storageSlots", 0)));
        }
        Map<String, List<LootTableEntry>> tables = new LinkedHashMap<>();
        for (Map.Entry<String, JsonNode> entry : required(root, "tables").properties()) {
            List<LootTableEntry> entries = new ArrayList<>();
            for (JsonNode row : entry.getValue()) {
                entries.add(new LootTableEntry(
                        text(row, "itemId"),
                        intField(row, "weight"),
                        intField(row, "minCount"),
                        intField(row, "maxCount")));
            }
            tables.put(entry.getKey(), List.copyOf(entries));
        }
        return new LootConfig(items, tables,
                intField(root, "searchTicks"),
                intField(root, "inventoryMaxSlots"),
                doubleField(root, "inventoryMaxWeight"),
                intField(root, "ammoRoundsPerItem"));
    }

    public static AffixConfig parseAffix(JsonNode root) {
        Map<String, AffixDefinition> definitions = new LinkedHashMap<>();
        for (Map.Entry<String, JsonNode> entry : required(root, "definitions").properties()) {
            String id = entry.getKey();
            JsonNode node = entry.getValue();
            List<AffixTier> tiers = new ArrayList<>();
            for (JsonNode tierNode : required(node, "tiers")) {
                List<AffixStatRoll> stats = new ArrayList<>();
                for (JsonNode statNode : required(tierNode, "stats")) {
                    stats.add(new AffixStatRoll(
                            StatKey.valueOf(text(statNode, "statKey")),
                            ModifierOp.valueOf(text(statNode, "op")),
                            text(statNode, "group"),
                            doubleField(statNode, "min"),
                            doubleField(statNode, "max")));
                }
                tiers.add(new AffixTier(
                        intField(tierNode, "tier"),
                        intField(tierNode, "minItemLevel"),
                        List.copyOf(stats)));
            }
            definitions.put(id, new AffixDefinition(
                    id,
                    text(node, "name"),
                    text(node, "flavorText"),
                    AffixSlot.valueOf(text(node, "slot")),
                    new LinkedHashSet<>(stringList(required(node, "allowedTags"))),
                    new LinkedHashSet<>(stringList(required(node, "conflictGroups"))),
                    intField(node, "weight"),
                    intField(node, "minItemLevel"),
                    List.copyOf(tiers)));
        }
        if (definitions.isEmpty()) {
            throw new IllegalArgumentException("affix.definitions must not be empty");
        }
        return new AffixConfig(definitions);
    }

    public static AiConfig parseAi(JsonNode root) {
        Map<AiRank, AiConfig.RankStats> ranks = new EnumMap<>(AiRank.class);
        for (Map.Entry<String, JsonNode> entry : required(root, "ranks").properties()) {
            JsonNode node = entry.getValue();
            ranks.put(AiRank.valueOf(entry.getKey()), new AiConfig.RankStats(
                    intField(node, "maxHealth"),
                    doubleField(node, "moveSpeed"),
                    doubleField(node, "visionRange"),
                    doubleField(node, "attackRange"),
                    doubleField(node, "preferredRange"),
                    intField(node, "weaponSlot"),
                    doubleField(node, "aimJitterDegrees")));
        }
        if (ranks.isEmpty()) {
            throw new IllegalArgumentException("ai.ranks must not be empty");
        }
        return new AiConfig(ranks);
    }

    public static TraderConfig parseTrader(JsonNode root) {
        Map<String, TraderConfig.Good> goods = new LinkedHashMap<>();
        for (Map.Entry<String, JsonNode> entry : required(root, "goods").properties()) {
            String itemId = entry.getKey();
            JsonNode node = entry.getValue();
            goods.put(itemId, new TraderConfig.Good(itemId,
                    intField(node, "buyPrice"), intField(node, "sellPrice")));
        }
        if (goods.isEmpty()) {
            throw new IllegalArgumentException("trader.goods must not be empty");
        }
        return new TraderConfig(goods);
    }

    public static MapGenerationConfig parseMapGeneration(JsonNode root) {
        Map<String, MapTemplateConfig> templates = new LinkedHashMap<>();
        for (Map.Entry<String, JsonNode> entry : required(root, "templates").properties()) {
            String code = entry.getKey();
            JsonNode node = entry.getValue();
            Map<ChunkRole, List<ChunkTemplateConfig>> pools = new EnumMap<>(ChunkRole.class);
            for (Map.Entry<String, JsonNode> poolEntry : required(node, "pools").properties()) {
                ChunkRole role = ChunkRole.valueOf(poolEntry.getKey());
                List<ChunkTemplateConfig> chunks = new ArrayList<>();
                for (JsonNode chunkNode : poolEntry.getValue()) {
                    chunks.add(parseChunk(chunkNode));
                }
                pools.put(role, List.copyOf(chunks));
            }
            Map<ChunkRole, Double> midRoleWeights = new EnumMap<>(ChunkRole.class);
            for (Map.Entry<String, JsonNode> weightEntry : required(node, "midRoleWeights").properties()) {
                midRoleWeights.put(ChunkRole.valueOf(weightEntry.getKey()),
                        number(weightEntry.getValue(), "midRoleWeights"));
            }
            templates.put(code, new MapTemplateConfig(
                    code,
                    intField(node, "minChunks"),
                    intField(node, "maxChunks"),
                    intField(node, "heightTiles"),
                    intField(node, "groundRow"),
                    doubleField(node, "hiddenBranchChance"),
                    intField(node, "endlessInitialChunks"),
                    pools,
                    midRoleWeights));
        }
        if (templates.isEmpty()) {
            throw new IllegalArgumentException("map_generation.templates must not be empty");
        }
        return new MapGenerationConfig(templates);
    }

    private static ChunkTemplateConfig parseChunk(JsonNode node) {
        List<PlatformSpec> platforms = new ArrayList<>();
        for (JsonNode p : required(node, "platforms")) {
            platforms.add(new PlatformSpec(
                    intField(p, "xTiles"),
                    intField(p, "yTiles"),
                    intField(p, "widthTiles"),
                    TileType.valueOf(text(p, "type"))));
        }
        List<LadderSpec> ladders = new ArrayList<>();
        for (JsonNode l : required(node, "ladders")) {
            ladders.add(new LadderSpec(
                    intField(l, "xTiles"),
                    intField(l, "yTiles"),
                    intField(l, "heightTiles")));
        }
        List<LootAnchorSpec> lootAnchors = new ArrayList<>();
        for (JsonNode l : required(node, "lootAnchors")) {
            lootAnchors.add(new LootAnchorSpec(
                    text(l, "id"),
                    text(l, "containerType"),
                    doubleField(l, "xTiles"),
                    doubleField(l, "yTiles"),
                    text(l, "lootTableId")));
        }
        List<AiSpawnSpec> aiSpawns = new ArrayList<>();
        for (JsonNode a : required(node, "aiSpawns")) {
            aiSpawns.add(new AiSpawnSpec(doubleField(a, "xTiles"), doubleField(a, "yTiles")));
        }
        Set<PortSide> entries = new LinkedHashSet<>();
        for (String side : stringList(required(node, "entries"))) {
            entries.add(PortSide.valueOf(side));
        }
        Set<PortSide> exits = new LinkedHashSet<>();
        for (String side : stringList(required(node, "exits"))) {
            exits.add(PortSide.valueOf(side));
        }
        return new ChunkTemplateConfig(
                text(node, "code"),
                ChunkRole.valueOf(text(node, "role")),
                intField(node, "widthTiles"),
                intField(node, "heightTiles"),
                intField(node, "weight"),
                entries,
                exits,
                platforms,
                ladders,
                lootAnchors,
                aiSpawns,
                doubleField(node, "spawnOffsetTiles"),
                doubleField(node, "extractOffsetTiles"));
    }

    public static DogTagConfig parseDogTag(JsonNode root) {
        return new DogTagConfig(
                doubleField(root, "scavDrawChance"),
                intField(root, "scavAffixCount"),
                intField(root, "bossMinDraw"),
                intField(root, "bossExtraDraw"),
                intField(root, "bossAffixMin"),
                intField(root, "bossAffixExtra"),
                intField(root, "itemLevel"));
    }

    private static JsonNode required(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) {
            throw new IllegalArgumentException("missing config field: " + field);
        }
        return value;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = required(node, field);
        if (!value.isString()) {
            throw new IllegalArgumentException("field must be string: " + field);
        }
        return value.asText();
    }

    private static int intFieldOrDefault(JsonNode node, String field, int defaultValue) {
        JsonNode value = node.path(field);
        return value.isNumber() ? value.asInt() : defaultValue;
    }

    private static int intField(JsonNode node, String field) {
        JsonNode value = required(node, field);
        if (!value.isNumber()) {
            throw new IllegalArgumentException("field must be number: " + field);
        }
        return value.asInt();
    }

    private static boolean boolField(JsonNode node, String field) {
        JsonNode value = required(node, field);
        if (!value.isBoolean()) {
            throw new IllegalArgumentException("field must be boolean: " + field);
        }
        return value.asBoolean();
    }

    private static double doubleField(JsonNode node, String field) {
        return number(required(node, field), field);
    }

    private static double number(JsonNode value, String field) {
        if (!value.isNumber()) {
            throw new IllegalArgumentException("field must be number: " + field);
        }
        return value.asDouble();
    }

    private static List<String> stringList(JsonNode array) {
        if (!array.isArray()) {
            throw new IllegalArgumentException("field must be array");
        }
        List<String> result = new ArrayList<>();
        for (JsonNode element : array) {
            result.add(element.asText());
        }
        return List.copyOf(result);
    }
}
