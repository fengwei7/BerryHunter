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

import static org.junit.jupiter.api.Assertions.assertEquals;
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
}
