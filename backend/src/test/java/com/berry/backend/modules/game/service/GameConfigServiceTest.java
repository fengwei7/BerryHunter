package com.berry.backend.modules.game.service;

import com.berry.backend.modules.game.config.TestGameConfig;
import com.berry.backend.modules.game.dto.GameConfigSaveDTO;
import com.berry.backend.modules.game.entity.GameConfigVersion;
import com.berry.backend.modules.game.exception.GameErrorCode;
import com.berry.backend.modules.game.exception.GameException;
import com.berry.backend.modules.game.repository.GameConfigVersionRepository;
import com.berry.backend.modules.game.service.impl.GameConfigServiceImpl;
import com.berry.backend.modules.game.simulation.component.AiRank;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import com.berry.backend.modules.game.simulation.item.ItemCategory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GameConfigServiceTest {

    @Mock
    private GameConfigVersionRepository configRepository;

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    @Test
    void loadSnapshot_parsesRealSeedTables() {
        when(configRepository.findAll()).thenReturn(TestGameConfig.rows());
        GameConfigServiceImpl service = new GameConfigServiceImpl(configRepository, objectMapper);

        ConfigSnapshot snapshot = service.loadSnapshot();

        assertEquals("2026-12-24-5", snapshot.tableVersion("combat"));
        assertEquals(36, snapshot.combatConfig().weapon("ak74m").damage());
        assertEquals(0.0, snapshot.combatConfig().weapon("ak74m").spreadDegrees(), 1e-9);
        assertEquals(0.12, snapshot.combatConfig().weapon("ak74m").spreadPerShotDegrees(), 1e-9);
        assertEquals(0.5, snapshot.combatConfig().weapon("ak74m").recoilPerShotDegrees(), 1e-9);
        assertEquals(100, snapshot.combatConfig().weapon("ak74m").maxDurability());
        assertTrue(snapshot.combatConfig().hasWeapon("m4a1"));
        assertTrue(snapshot.combatConfig().hasWeapon("mp5"));
        assertTrue(snapshot.combatConfig().hasMod("ak_muzzle_brake"));
        assertEquals("绷带", snapshot.lootConfig().item("bandage").name());
        assertEquals(ItemCategory.BACKPACK, snapshot.lootConfig().item("backpack_scav").category());
        assertEquals(8, snapshot.lootConfig().item("backpack_scav").storageSlots());
        assertEquals(4, snapshot.lootConfig().item("armor_vest").storageSlots());
        assertEquals(2500, snapshot.traderConfig().good("backpack_scav").buyPrice());
        assertTrue(snapshot.affixConfig().definitions().containsKey("sharp"));
        assertEquals(50, snapshot.aiConfig().stats(AiRank.SCAV).maxHealth());
        assertEquals(1, snapshot.dogTagConfig().bossExtraDraw());
        assertTrue(snapshot.mapGenerationConfig().hasTemplate("factory"));
        assertEquals(32000, snapshot.traderConfig().good("ak74m").buyPrice());
        assertFalse(snapshot.version().isBlank());
    }

    @Test
    void refreshCache_invalidCombatFailsFastWithoutDefaults() {
        List<GameConfigVersion> rows = TestGameConfig.rows();
        rows.stream().filter(r -> "combat".equals(r.getConfigName()))
                .findFirst().orElseThrow().setContent("{not-json");
        when(configRepository.findAll()).thenReturn(rows);
        GameConfigServiceImpl service = new GameConfigServiceImpl(configRepository, objectMapper);

        GameException e = assertThrows(GameException.class, service::refreshCache);
        assertEquals(GameErrorCode.CONFIG_INVALID.getCode(), e.getCode());
    }

    @Test
    void refreshCache_missingRequiredTableFailsFast() {
        List<GameConfigVersion> rows = TestGameConfig.rows();
        rows.removeIf(r -> "trader".equals(r.getConfigName()));
        when(configRepository.findAll()).thenReturn(rows);
        GameConfigServiceImpl service = new GameConfigServiceImpl(configRepository, objectMapper);

        GameException e = assertThrows(GameException.class, service::refreshCache);
        assertEquals(GameErrorCode.CONFIG_NOT_FOUND.getCode(), e.getCode());
    }

    @Test
    void updateAndDelete_validateConfigRules() {
        when(configRepository.findByName("combat")).thenReturn(TestGameConfig.rows().stream()
                .filter(r -> "combat".equals(r.getConfigName())).findFirst().orElseThrow());
        GameConfigServiceImpl service = new GameConfigServiceImpl(configRepository, objectMapper);

        GameConfigSaveDTO bad = new GameConfigSaveDTO();
        bad.setConfigVersion("x");
        bad.setContent("{bad");
        GameException invalid = assertThrows(GameException.class,
                () -> service.updateConfig("combat", bad));
        assertEquals(GameErrorCode.CONFIG_INVALID.getCode(), invalid.getCode());

        GameException requiredDelete = assertThrows(GameException.class,
                () -> service.deleteConfig("combat"));
        assertEquals(GameErrorCode.CONFIG_TABLE_REQUIRED.getCode(), requiredDelete.getCode());
    }
}
