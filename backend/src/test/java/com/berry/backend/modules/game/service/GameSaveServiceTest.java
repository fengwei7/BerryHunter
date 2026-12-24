package com.berry.backend.modules.game.service;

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
        org.mockito.Mockito.lenient().when(gameConfigService.loadSnapshot()).thenReturn(ConfigSnapshot.empty());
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
}
