package com.berry.backend.modules.game.service;

import com.berry.backend.modules.game.config.TestGameConfig;

import com.berry.backend.modules.game.entity.PlayerHideout;
import com.berry.backend.modules.game.repository.PlayerCharacterRepository;
import com.berry.backend.modules.game.repository.PlayerHideoutRepository;
import com.berry.backend.modules.game.service.impl.GameSaveServiceImpl;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import com.berry.backend.modules.game.simulation.combat.PlayerLoadout;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import com.berry.backend.modules.game.exception.GameErrorCode;
import com.berry.backend.modules.game.exception.GameException;
import org.junit.jupiter.api.Assertions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GameSaveServiceTest {

    @Mock
    private PlayerHideoutRepository hideoutRepository;
    @Mock
    private PlayerCharacterRepository characterRepository;
    @Mock
    private GameConfigService gameConfigService;

    private final ObjectMapper objectMapper = JsonMapper.builder().build();
    private GameSaveServiceImpl service;

    @BeforeEach
    void setUp() {
        org.mockito.Mockito.lenient().when(gameConfigService.loadSnapshot()).thenReturn(TestGameConfig.snapshot());
        service = new GameSaveServiceImpl(hideoutRepository, characterRepository, objectMapper, gameConfigService);
    }

    @Test
    void newAccount_getsStarterWeaponsAndSupplies() {
        when(hideoutRepository.findByUserId(1L)).thenReturn(null);

        PlayerHideout created = service.loadOrCreateHideout(1L);

        assertTrue(created.getStashItems().contains("starter-ak74m-1"));
        assertTrue(created.getStashItems().contains("starter-ak74m-2"));
        assertTrue(created.getStashItems().contains("starter-pm-1"));
        assertTrue(created.getStashItems().contains("starter-bandage-1"));
        assertTrue(created.getStashItems().contains("starter-backpack-1"));
        verify(hideoutRepository).save(created);
    }

    @Test
    void existingHideout_doesNotRegrantStarterGear() {
        PlayerHideout hideout = new PlayerHideout();
        hideout.setId(1L);
        hideout.setUserId(3L);
        hideout.setStashItems("[]");
        when(hideoutRepository.findByUserId(3L)).thenReturn(hideout);

        PlayerHideout result = service.loadOrCreateHideout(3L);

        assertTrue(result.getStashItems().equals("[]"));
        verify(hideoutRepository, never()).save(hideout);
    }

    @Test
    void loadDeploymentLoadout_picksAkThenPmFromStash() {
        PlayerHideout hideout = new PlayerHideout();
        hideout.setStashItems("[{\"itemInstanceCode\":\"a1\",\"itemId\":\"ak74m\"},"
                + "{\"itemInstanceCode\":\"a2\",\"itemId\":\"ak74m\"},"
                + "{\"itemInstanceCode\":\"p1\",\"itemId\":\"pm\"},"
                + "{\"itemInstanceCode\":\"b1\",\"itemId\":\"bandage\"}]");
        when(hideoutRepository.findByUserId(2L)).thenReturn(hideout);

        PlayerLoadout loadout = service.loadDeploymentLoadout(2L);

        assertEquals(2, loadout.weapons().size());
        assertEquals("ak74m", loadout.weapons().get(0).weaponCode());
        assertEquals("a1", loadout.weapons().get(0).itemInstanceCode());
        assertEquals("pm", loadout.weapons().get(1).weaponCode());
        assertEquals("p1", loadout.weapons().get(1).itemInstanceCode());
    }

    @Test
    void loadDeploymentLoadout_emptyWhenStashHasNoWeapon() {
        PlayerHideout hideout = new PlayerHideout();
        hideout.setStashItems("[{\"itemInstanceCode\":\"b1\",\"itemId\":\"bandage\"}]");
        when(hideoutRepository.findByUserId(4L)).thenReturn(hideout);

        PlayerLoadout loadout = service.loadDeploymentLoadout(4L);

        assertTrue(loadout.weapons().isEmpty());
    }

    @Test
    void syncHideout_appliesWhitelistedChangesWithOptimisticLock() {
        PlayerHideout hideout = new PlayerHideout();
        hideout.setId(7L);
        hideout.setUserId(9L);
        hideout.setVersion(3);
        hideout.setRubles(10L);
        hideout.setStashItems("[]");
        hideout.setLoadoutPresets("[]");
        hideout.setFacilityLevels("{}");
        when(hideoutRepository.findByUserId(9L)).thenReturn(hideout);
        when(hideoutRepository.findByUserId(9L)).thenReturn(hideout);

        String changes = "{\"rubles\":500,\"hideoutLevel\":2,\"facilityLevels\":{\"workbench\":1},"
                + "\"stash\":[{\"itemInstanceCode\":\"s1\",\"itemId\":\"ak74m\"}],"
                + "\"loadoutPresets\":[{\"id\":\"active\",\"name\":\"出击配装\","
                + "\"items\":[{\"id\":\"s1\",\"itemId\":\"ak74m\"}]}]}";
        service.syncHideout(9L, changes, 3);

        assertEquals(500L, hideout.getRubles());
        assertEquals(2, hideout.getHideoutLevel());
        assertTrue(hideout.getFacilityLevels().contains("workbench"));
        assertTrue(hideout.getStashItems().contains("s1"));
        assertTrue(hideout.getLoadoutPresets().contains("active"));
        verify(hideoutRepository).save(hideout);

        GameException versionConflict = assertThrows(GameException.class,
                () -> service.syncHideout(9L, changes, 2));
        assertEquals(GameErrorCode.SAVE_VERSION_CONFLICT.getCode(), versionConflict.getCode());

        GameException invalid = assertThrows(GameException.class,
                () -> service.syncHideout(9L, "{\"rubles\":-1}", 3));
        assertEquals(GameErrorCode.SAVE_INVALID_DATA.getCode(), invalid.getCode());

        GameException invalidJson = assertThrows(GameException.class,
                () -> service.syncHideout(9L, "not-json", 3));
        assertEquals(GameErrorCode.SAVE_INVALID_DATA.getCode(), invalidJson.getCode());
    }

    @Test
    void loadDeploymentLoadout_usesActivePresetBeforeAutoPriority() {
        PlayerHideout hideout = new PlayerHideout();
        hideout.setStashItems("[{\"itemInstanceCode\":\"a1\",\"itemId\":\"ak74m\"},"
                + "{\"itemInstanceCode\":\"a2\",\"itemId\":\"ak74m\"},"
                + "{\"itemInstanceCode\":\"p1\",\"itemId\":\"pm\"}]");
        // 主动只选第二把 AK + PM、并调整顺序（PM 在前）
        hideout.setLoadoutPresets("[{\"id\":\"active\",\"name\":\"出击配装\","
                + "\"items\":[{\"id\":\"p1\",\"itemId\":\"pm\"},"
                + "{\"id\":\"a2\",\"itemId\":\"ak74m\"}]}]");
        when(hideoutRepository.findByUserId(5L)).thenReturn(hideout);

        PlayerLoadout loadout = service.loadDeploymentLoadout(5L);

        assertEquals(2, loadout.weapons().size());
        assertEquals("pm", loadout.weapons().get(0).weaponCode());
        assertEquals("p1", loadout.weapons().get(0).itemInstanceCode());
        assertEquals("ak74m", loadout.weapons().get(1).weaponCode());
        assertEquals("a2", loadout.weapons().get(1).itemInstanceCode());
    }

    @Test
    void loadDeploymentLoadout_fallsBackToAutoWhenActivePresetItemMissing() {
        PlayerHideout hideout = new PlayerHideout();
        hideout.setStashItems("[{\"itemInstanceCode\":\"a1\",\"itemId\":\"ak74m\"},"
                + "{\"itemInstanceCode\":\"p1\",\"itemId\":\"pm\"}]");
        hideout.setLoadoutPresets("[{\"id\":\"active\",\"name\":\"出击配装\","
                + "\"items\":[{\"id\":\"gone\",\"itemId\":\"ak74m\"}]}]");
        when(hideoutRepository.findByUserId(6L)).thenReturn(hideout);

        PlayerLoadout loadout = service.loadDeploymentLoadout(6L);

        assertEquals(2, loadout.weapons().size());
        assertEquals("ak74m", loadout.weapons().get(0).weaponCode());
        assertEquals("pm", loadout.weapons().get(1).weaponCode());
    }

    @Test
    void traderBuyAndSell_updateRublesAndStash() {
        PlayerHideout hideout = new PlayerHideout();
        hideout.setId(20L);
        hideout.setUserId(20L);
        hideout.setRubles(5000L);
        hideout.setStashItems("[{\"itemInstanceCode\":\"gold-1\",\"itemId\":\"gold_chain\"}]");
        when(hideoutRepository.findByUserId(20L)).thenReturn(hideout);

        service.buyFromTrader(20L, "bandage");
        assertEquals(4700L, hideout.getRubles());
        assertTrue(hideout.getStashItems().contains("bandage"));
        assertTrue(hideout.getStashItems().contains("trade-"));

        service.sellToTrader(20L, "gold-1");
        assertEquals(5900L, hideout.getRubles());
        assertTrue(!hideout.getStashItems().contains("gold-1"));

        GameException insufficient = assertThrows(GameException.class,
                () -> service.buyFromTrader(20L, "ak74m"));
        assertEquals(GameErrorCode.INSUFFICIENT_FUNDS.getCode(), insufficient.getCode());
    }

    @Test
    void workbenchInstallRemove_validateSlotAndRubles() {
        PlayerHideout hideout = new PlayerHideout();
        hideout.setId(21L);
        hideout.setUserId(21L);
        hideout.setRubles(5000L);
        hideout.setStashItems("[{\"itemInstanceCode\":\"ak-1\",\"itemId\":\"ak74m\"}]");
        when(hideoutRepository.findByUserId(21L)).thenReturn(hideout);

        service.installWeaponMod(21L, "ak-1", "ak_muzzle_brake");
        assertEquals(3500L, hideout.getRubles());
        assertTrue(hideout.getStashItems().contains("ak_muzzle_brake"));
        PlayerLoadout loadout = service.loadDeploymentLoadout(21L);
        assertEquals(1, loadout.weapons().size());
        assertEquals(List.of("ak_muzzle_brake"), loadout.weapons().get(0).mods());

        // 同槽位再安装其他配件应被拒绝（这里用同 mod 模拟已占用）
        GameException occupied = assertThrows(GameException.class,
                () -> service.installWeaponMod(21L, "ak-1", "ak_muzzle_brake"));
        assertEquals(GameErrorCode.MOD_SLOT_OCCUPIED.getCode(), occupied.getCode());

        // 不支持的武器配件
        GameException notAllowed = assertThrows(GameException.class,
                () -> service.installWeaponMod(21L, "ak-1", "pm_extended_mag"));
        assertEquals(GameErrorCode.MOD_NOT_ALLOWED.getCode(), notAllowed.getCode());

        service.removeWeaponMod(21L, "ak-1", "ak_muzzle_brake");
        assertTrue(!hideout.getStashItems().contains("ak_muzzle_brake"));
        assertEquals(3500L, hideout.getRubles());
    }

    @Test
    void repairWeapon_consumesRublesAndRestoresDurability() {
        PlayerHideout hideout = new PlayerHideout();
        hideout.setId(30L);
        hideout.setUserId(30L);
        hideout.setRubles(5000L);
        hideout.setStashItems("[{\"itemInstanceCode\":\"ak-worn\",\"itemId\":\"ak74m\",\"durability\":20.0}]");
        when(hideoutRepository.findByUserId(30L)).thenReturn(hideout);

        service.repairWeapon(30L, "ak-worn");
        assertEquals(4360L, hideout.getRubles());
        assertTrue(hideout.getStashItems().contains("\"durability\":100.0"));

        GameException full = assertThrows(GameException.class,
                () -> service.repairWeapon(30L, "ak-worn"));
        assertEquals(GameErrorCode.WEAPON_NOT_DAMAGED.getCode(), full.getCode());

        GameException notFound = assertThrows(GameException.class,
                () -> service.repairWeapon(30L, "missing"));
        assertEquals(GameErrorCode.ITEM_NOT_FOUND.getCode(), notFound.getCode());
    }

    @Test
    void loadDeploymentLoadout_includesArmorAndAmmo() {
        PlayerHideout hideout = new PlayerHideout();
        hideout.setStashItems("[{\"itemInstanceCode\":\"w1\",\"itemId\":\"ak74m\"},"
                + "{\"itemInstanceCode\":\"a1\",\"itemId\":\"armor_vest\",\"durability\":50.0},"
                + "{\"itemInstanceCode\":\"am1\",\"itemId\":\"ammo_545\",\"count\":30},"
                + "{\"itemInstanceCode\":\"am2\",\"itemId\":\"ammo_918\",\"count\":30}]");
        when(hideoutRepository.findByUserId(40L)).thenReturn(hideout);

        PlayerLoadout loadout = service.loadDeploymentLoadout(40L);

        assertEquals(1, loadout.weapons().size());
        assertEquals("ak74m", loadout.weapons().get(0).weaponCode());
        assertEquals("armor_vest", loadout.armor().armorId());
        assertEquals("a1", loadout.armor().itemInstanceCode());
        assertEquals(50.0, loadout.armor().durability(), 1e-9);
        assertEquals(1, loadout.ammos().size());
        assertEquals("am1", loadout.ammos().get(0).itemInstanceCode());
        assertEquals(30, loadout.ammos().get(0).count());
        assertTrue(loadout.deployedItemCodes().containsAll(List.of("w1", "a1", "am1")));
    }

    @Test
    void repairArmorAndBuyAmmoStack() {
        PlayerHideout hideout = new PlayerHideout();
        hideout.setId(41L);
        hideout.setUserId(41L);
        hideout.setRubles(5000L);
        hideout.setStashItems("[{\"itemInstanceCode\":\"a1\",\"itemId\":\"armor_vest\",\"durability\":20.0}]");
        when(hideoutRepository.findByUserId(41L)).thenReturn(hideout);

        service.repairWeapon(41L, "a1");
        assertEquals(4640L, hideout.getRubles());
        assertTrue(hideout.getStashItems().contains("80.0"));

        service.buyFromTrader(41L, "ammo_545");
        assertTrue(hideout.getRubles() == 3740L);
        assertTrue(hideout.getStashItems().contains("\"count\":30"));
    }
}
