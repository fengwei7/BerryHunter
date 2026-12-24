package com.berry.backend.modules.game.service;

import com.berry.backend.modules.game.entity.PlayerCharacter;
import com.berry.backend.modules.game.entity.PlayerHideout;
import com.berry.backend.modules.game.entity.RaidLog;
import com.berry.backend.modules.game.repository.PlayerCharacterRepository;
import com.berry.backend.modules.game.repository.PlayerHideoutRepository;
import com.berry.backend.modules.game.repository.RaidLogRepository;
import com.berry.backend.modules.game.service.impl.GameSettlementServiceImpl;
import com.berry.backend.modules.game.simulation.item.ItemCategory;
import com.berry.backend.modules.game.simulation.item.ItemInstance;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidResultSummary;
import com.berry.backend.modules.game.simulation.protocol.RoomEndedEvent;
import com.berry.backend.modules.system.entity.SysUser;
import com.berry.backend.modules.system.repository.SysUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GameSettlementServiceTest {

    @Mock
    private GameSaveService gameSaveService;
    @Mock
    private SysUserRepository sysUserRepository;
    @Mock
    private RaidLogRepository raidLogRepository;
    @Mock
    private PlayerHideoutRepository hideoutRepository;
    @Mock
    private PlayerCharacterRepository characterRepository;

    private final ObjectMapper objectMapper = JsonMapper.builder().build();
    private GameSettlementServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new GameSettlementServiceImpl(gameSaveService, sysUserRepository, raidLogRepository,
                hideoutRepository, characterRepository, objectMapper);
    }

    @Test
    void settle_writesRaidLogAndHideoutStash() {
        SysUser user = new SysUser();
        user.setId(101L);
        user.setCode("user-code-1");
        when(sysUserRepository.findByCode("user-code-1")).thenReturn(user);
        when(raidLogRepository.findByUserIdAndRaidCode(101L, "raid-1")).thenReturn(null);
        PlayerHideout hideout = new PlayerHideout();
        hideout.setId(1L);
        hideout.setUserId(101L);
        hideout.setStashItems("[]");
        when(gameSaveService.loadOrCreateHideout(101L)).thenReturn(hideout);
        PlayerCharacter character = new PlayerCharacter();
        character.setId(2L);
        character.setUserId(101L);
        character.setStats("{}");
        when(gameSaveService.loadOrCreateCharacter(101L)).thenReturn(character);

        ItemInstance item = new ItemInstance("item-1", "gold_chain", "金链",
                ItemCategory.VALUABLE, 0.5, 1, 1, List.of());
        ItemInstance dogTag = new ItemInstance("item-2", "dog_tag_scav", "Scav 狗牌",
                ItemCategory.DOG_TAG, 0.05, 1, 1, List.of());
        RaidResultSummary result = new RaidResultSummary("raid-1", "extracted", 120, 2,
                List.of(item, dogTag), List.of(), List.of(dogTag));
        RoomEndedEvent event = new RoomEndedEvent("room-1", "raid-1", "user-code-1",
                "factory", "seed-1", "standard", "layout-1", "cfg-1", result, List.of());

        service.settle(event);

        ArgumentCaptor<RaidLog> logCaptor = ArgumentCaptor.forClass(RaidLog.class);
        verify(raidLogRepository).save(logCaptor.capture());
        RaidLog saved = logCaptor.getValue();
        assertTrue(saved.getRaidCode().equals("raid-1"));
        assertTrue(saved.getLootItems().contains("gold_chain"));
        assertTrue(saved.getKillsAi() == 2);
        assertTrue(saved.getMapMode().equals("standard"));
        assertTrue(hideout.getStashItems().contains("item-1"));
        assertTrue(hideout.getStashItems().contains("item-2"));
        assertTrue(character.getStats().contains("totalRaids"));
        verify(hideoutRepository).save(hideout);
        verify(characterRepository).save(character);

        // 幂等：第二次直接跳过
        when(raidLogRepository.findByUserIdAndRaidCode(101L, "raid-1")).thenReturn(saved);
        service.settle(event);
        verify(raidLogRepository, times(1)).save(any(RaidLog.class));
    }

    @Test
    void settle_deathRemovesDeployedWeaponsFromStash() {
        SysUser user = new SysUser();
        user.setId(102L);
        user.setCode("user-code-2");
        when(sysUserRepository.findByCode("user-code-2")).thenReturn(user);
        when(raidLogRepository.findByUserIdAndRaidCode(102L, "raid-2")).thenReturn(null);
        PlayerHideout hideout = new PlayerHideout();
        hideout.setId(2L);
        hideout.setUserId(102L);
        hideout.setStashItems("[{\"itemInstanceCode\":\"starter-ak74m-1\",\"itemId\":\"ak74m\"},"
                + "{\"itemInstanceCode\":\"starter-pm-1\",\"itemId\":\"pm\"}]");
        when(gameSaveService.loadOrCreateHideout(102L)).thenReturn(hideout);
        PlayerCharacter character = new PlayerCharacter();
        character.setId(3L);
        character.setUserId(102L);
        character.setStats("{}");
        when(gameSaveService.loadOrCreateCharacter(102L)).thenReturn(character);

        ItemInstance lostWeapon = new ItemInstance("starter-ak74m-1", "ak74m", "AK-74M",
                ItemCategory.WEAPON, 3.3, 4, 2, List.of());
        RaidResultSummary result = new RaidResultSummary("raid-2", "died", 30, 0,
                List.of(), List.of(lostWeapon), List.of());
        RoomEndedEvent event = new RoomEndedEvent("room-2", "raid-2", "user-code-2",
                "factory", "seed-2", "standard", "layout-2", "cfg-1", result,
                List.of("starter-ak74m-1"));

        service.settle(event);

        assertFalse(hideout.getStashItems().contains("starter-ak74m-1"));
        assertTrue(hideout.getStashItems().contains("starter-pm-1"));
        verify(hideoutRepository).save(hideout);
    }

    @Test
    void settle_multiplePlayersSameRaidWritePerUserLogsAndStashes() {
        SysUser userA = new SysUser();
        userA.setId(201L);
        userA.setCode("user-a");
        SysUser userB = new SysUser();
        userB.setId(202L);
        userB.setCode("user-b");
        when(sysUserRepository.findByCode("user-a")).thenReturn(userA);
        when(sysUserRepository.findByCode("user-b")).thenReturn(userB);
        when(raidLogRepository.findByUserIdAndRaidCode(201L, "raid-shared")).thenReturn(null);
        when(raidLogRepository.findByUserIdAndRaidCode(202L, "raid-shared")).thenReturn(null);

        PlayerHideout hideoutA = new PlayerHideout();
        hideoutA.setId(11L);
        hideoutA.setStashItems("[]");
        PlayerHideout hideoutB = new PlayerHideout();
        hideoutB.setId(12L);
        hideoutB.setStashItems("[]");
        when(gameSaveService.loadOrCreateHideout(201L)).thenReturn(hideoutA);
        when(gameSaveService.loadOrCreateHideout(202L)).thenReturn(hideoutB);
        PlayerCharacter charA = new PlayerCharacter();
        charA.setId(21L);
        charA.setStats("{}");
        PlayerCharacter charB = new PlayerCharacter();
        charB.setId(22L);
        charB.setStats("{}");
        when(gameSaveService.loadOrCreateCharacter(201L)).thenReturn(charA);
        when(gameSaveService.loadOrCreateCharacter(202L)).thenReturn(charB);

        ItemInstance itemA = new ItemInstance("item-a", "gold_chain", "金链",
                ItemCategory.VALUABLE, 0.5, 1, 1, List.of());
        ItemInstance itemB = new ItemInstance("item-b", "hard_drive", "硬盘",
                ItemCategory.VALUABLE, 0.3, 1, 1, List.of());
        RoomEndedEvent eventA = new RoomEndedEvent("room-s", "raid-shared", "user-a",
                "factory", "seed", "standard", "layout", "cfg",
                new RaidResultSummary("raid-shared", "extracted", 60, 1,
                        List.of(itemA), List.of(), List.of()), List.of());
        RoomEndedEvent eventB = new RoomEndedEvent("room-s", "raid-shared", "user-b",
                "factory", "seed", "standard", "layout", "cfg",
                new RaidResultSummary("raid-shared", "extracted", 60, 2,
                        List.of(itemB), List.of(), List.of()), List.of());

        service.settle(eventA);
        service.settle(eventB);

        verify(raidLogRepository, times(2)).save(any(RaidLog.class));
        assertTrue(hideoutA.getStashItems().contains("item-a"));
        assertTrue(hideoutB.getStashItems().contains("item-b"));
        verify(hideoutRepository).save(hideoutA);
        verify(hideoutRepository).save(hideoutB);
        verify(characterRepository).save(charA);
        verify(characterRepository).save(charB);
    }

    @Test
    void settle_extractUpdatesDeployedWeaponDurabilityInStash() {
        SysUser user = new SysUser();
        user.setId(301L);
        user.setCode("durability-user");
        when(sysUserRepository.findByCode("durability-user")).thenReturn(user);
        when(raidLogRepository.findByUserIdAndRaidCode(301L, "raid-dur")).thenReturn(null);
        PlayerHideout hideout = new PlayerHideout();
        hideout.setId(31L);
        hideout.setStashItems("[{\"itemInstanceCode\":\"w1\",\"itemId\":\"ak74m\",\"durability\":100.0}]");
        when(gameSaveService.loadOrCreateHideout(301L)).thenReturn(hideout);
        PlayerCharacter character = new PlayerCharacter();
        character.setId(32L);
        character.setStats("{}");
        when(gameSaveService.loadOrCreateCharacter(301L)).thenReturn(character);
        RoomEndedEvent event = new RoomEndedEvent("room-dur", "raid-dur", "durability-user",
                "factory", "seed", "standard", "layout", "cfg",
                new RaidResultSummary("raid-dur", "extracted", 30, 2,
                        List.of(), List.of(), List.of()),
                List.of("w1"), java.util.Map.of("w1", 42.5));
        service.settle(event);
        assertTrue(hideout.getStashItems().contains("42.5"));
        verify(hideoutRepository).save(hideout);
    }
}
