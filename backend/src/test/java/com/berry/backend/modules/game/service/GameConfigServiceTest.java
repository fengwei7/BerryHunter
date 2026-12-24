package com.berry.backend.modules.game.service;

import com.berry.backend.modules.game.entity.GameConfigVersion;
import com.berry.backend.modules.game.repository.GameConfigVersionRepository;
import com.berry.backend.modules.game.service.impl.GameConfigServiceImpl;
import com.berry.backend.modules.game.simulation.component.AiRank;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GameConfigServiceTest {

    @Mock
    private GameConfigVersionRepository configRepository;

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    private GameConfigVersion row(String name, String version, String content) {
        GameConfigVersion item = new GameConfigVersion();
        item.setConfigName(name);
        item.setConfigVersion(version);
        item.setContent(content);
        return item;
    }

    @Test
    void refreshCache_parsesAllTablesIntoSnapshot() {
        String combat = """
                {
                  "defaultLoadout": ["ak74m"],
                  "armorPenetrationPerRating": 5.0,
                  "armorBluntDamageFactor": 0.2,
                  "armorDurabilityLossFactor": 0.25,
                  "weapons": {
                    "ak74m": {
                      "name": "AK-74M", "damage": 40, "fireRateRpm": 600.0, "magazineSize": 30,
                      "reserveAmmo": 90, "reloadTicks": 90, "spreadDegrees": 0.0,
                      "spreadPerShotDegrees": 0.5, "maxSpreadDegrees": 4.0,
                      "recoilPerShotDegrees": 0.6, "maxRecoilDegrees": 3.0,
                      "recoilRecoveryTicks": 35, "ammoId": "ammo_545",
                      "maxDurability": 100, "durabilityLossPerShot": 0.25,
                      "wornPenalty": 0.5, "repairCostPerPoint": 8.0
                    }
                  },
                  "ammos": {
                    "ammo_545": {
                      "velocity": 900.0, "gravity": 40.0, "damageMultiplier": 1.0,
                      "penetration": 25.0, "armorPenetration": 15.0, "maxRange": 1500.0,
                      "falloffStart": 800.0, "falloffPerUnit": 0.001, "damageDecayPerPenetration": 0.15
                    }
                  },
                  "limbMultipliers": {"HEAD": 2.0},
                  "explosion": {
                    "radius": 140.0, "damage": 80, "fragmentCount": 8, "fragmentDamage": 15,
                    "fragmentSpeed": 600.0, "fragmentPenetration": 10.0, "fuseTicks": 45,
                    "throwSpeed": 420.0, "gravity": 600.0, "bounceDamping": 0.45,
                    "knockback": 220.0, "occludedDamageFactor": 0.15, "fragmentSpreadDegrees": 360.0
                  }
                }
                """;
        String loot = """
                {
                  "items": {
                    "bandage": {"name": "绷带", "category": "MEDICAL", "weight": 0.1,
                      "gridWidth": 1, "gridHeight": 1, "tags": ["medical"],
                      "maxAffixes": 0, "lootTableId": "common"}
                  },
                  "tables": {"common": [{"itemId": "bandage", "weight": 60, "minCount": 1, "maxCount": 1}]},
                  "searchTicks": 30, "inventoryMaxSlots": 20, "inventoryMaxWeight": 30.0
                }
                """;
        String affix = """
                {
                  "definitions": {
                    "sharp": {"name": "锋锐", "flavorText": "子弹更懂骨头", "slot": "PREFIX",
                      "allowedTags": ["all"], "conflictGroups": ["damage"], "weight": 100, "minItemLevel": 1,
                      "tiers": [{"tier": 1, "minItemLevel": 1,
                        "stats": [{"statKey": "DAMAGE_MULTIPLIER", "op": "ADD_PERCENT",
                                   "group": "damage", "min": 5, "max": 10}]}]}
                  }
                }
                """;
        String ai = """
                {"ranks": {"SCAV": {"maxHealth": 50, "moveSpeed": 120.0, "visionRange": 420.0,
                  "attackRange": 360.0, "preferredRange": 220.0, "weaponSlot": 1, "aimJitterDegrees": 5.0}}}
                """;
        String dogTag = """
                {"scavDrawChance": 1.0, "scavAffixCount": 1, "bossMinDraw": 2,
                 "bossExtraDraw": 1, "bossAffixMin": 2, "bossAffixExtra": 1, "itemLevel": 1}
                """;
        when(configRepository.findAll()).thenReturn(List.of(
                row("combat", "v1", combat),
                row("loot", "v1", loot),
                row("affix", "v1", affix),
                row("ai", "v1", ai),
                row("dog_tag", "v1", dogTag)));

        GameConfigServiceImpl service = new GameConfigServiceImpl(configRepository, objectMapper);
        ConfigSnapshot snapshot = service.loadSnapshot();

        assertEquals("v1", snapshot.tableVersion("combat"));
        assertEquals(40, snapshot.combatConfig().weapon("ak74m").damage());
        assertEquals(0.0, snapshot.combatConfig().weapon("ak74m").spreadDegrees(), 1e-9);
        assertEquals(0.5, snapshot.combatConfig().weapon("ak74m").spreadPerShotDegrees(), 1e-9);
        assertEquals(0.6, snapshot.combatConfig().weapon("ak74m").recoilPerShotDegrees(), 1e-9);
        assertEquals(35, snapshot.combatConfig().weapon("ak74m").recoilRecoveryTicks());
        assertEquals(30, snapshot.lootConfig().searchTicks());
        assertEquals("绷带", snapshot.lootConfig().item("bandage").name());
        assertTrue(snapshot.affixConfig().definitions().containsKey("sharp"));
        assertEquals(50, snapshot.aiConfig().stats(AiRank.SCAV).maxHealth());
        assertEquals(1, snapshot.dogTagConfig().bossExtraDraw());
        assertFalse(snapshot.version().isBlank());
    }

    @Test
    void invalidCombatJson_fallsBackToDefaults() {
        when(configRepository.findAll()).thenReturn(List.of(row("combat", "bad", "{not-json")));
        GameConfigServiceImpl service = new GameConfigServiceImpl(configRepository, objectMapper);

        ConfigSnapshot snapshot = service.loadSnapshot();

        assertEquals(36, snapshot.combatConfig().weapon("ak74m").damage());
        assertEquals(0.0, snapshot.combatConfig().weapon("ak74m").spreadDegrees(), 1e-9);
    }

    @Test
    void refreshCache_parsesMapGenerationTable() {
        String chunk = """
                {"code":"start_a","role":"START","widthTiles":12,"heightTiles":24,"weight":10,
                 "entries":["WEST","EAST"],"exits":["WEST","EAST"],
                 "platforms":[{"xTiles":4,"yTiles":14,"widthTiles":4,"type":"SOLID"}],
                 "ladders":[{"xTiles":2,"yTiles":12,"heightTiles":6}],
                 "lootAnchors":[{"id":"loot-a","containerType":"crate","xTiles":8,"yTiles":17,"lootTableId":"common"}],
                 "aiSpawns":[{"xTiles":6,"yTiles":17}],
                 "spawnOffsetTiles":2.0,"extractOffsetTiles":0.0}
                """;
        String map = """
                {"templates":{"test_map":{"minChunks":2,"maxChunks":3,"heightTiles":24,"groundRow":18,
                  "hiddenBranchChance":0.1,"endlessInitialChunks":2,
                  "pools":{"START":[%s],"END":[%s],"COMBAT":[%s]},
                  "midRoleWeights":{"COMBAT":1.0}}}}
                """.formatted(chunk, chunk.replace("start_a", "end_a").replace("START", "END"),
                chunk.replace("start_a", "combat_a").replace("START", "COMBAT"));
        when(configRepository.findAll()).thenReturn(List.of(row("map_generation", "m1", map)));
        GameConfigServiceImpl service = new GameConfigServiceImpl(configRepository, objectMapper);

        ConfigSnapshot snapshot = service.loadSnapshot();

        assertTrue(snapshot.mapGenerationConfig().hasTemplate("test_map"));
        assertEquals("start_a", snapshot.mapGenerationConfig().template("test_map")
                .pool(com.berry.backend.modules.game.simulation.map.ChunkRole.START).get(0).code());
    }
}
