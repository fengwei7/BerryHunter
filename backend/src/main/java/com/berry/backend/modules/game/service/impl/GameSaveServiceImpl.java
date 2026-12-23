package com.berry.backend.modules.game.service.impl;

import com.berry.backend.modules.game.entity.PlayerCharacter;
import com.berry.backend.modules.game.entity.PlayerHideout;
import com.berry.backend.modules.game.exception.GameErrorCode;
import com.berry.backend.modules.game.exception.GameException;
import com.berry.backend.modules.game.repository.PlayerCharacterRepository;
import com.berry.backend.modules.game.repository.PlayerHideoutRepository;
import com.berry.backend.modules.game.service.GameSaveService;
import com.berry.backend.modules.game.simulation.combat.CombatConfig;
import com.berry.backend.modules.game.simulation.combat.PlayerLoadout;
import com.berry.backend.modules.game.simulation.item.ItemInstance;
import com.berry.backend.modules.game.simulation.item.LootConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 游戏存档服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GameSaveServiceImpl implements GameSaveService {

    private static final int INITIAL_GEAR_VERSION = 1;
    private static final int MAX_DEPLOYED_WEAPONS = 2;
    private static final String EMPTY_ARRAY = "[]";

    private final PlayerHideoutRepository hideoutRepository;
    private final PlayerCharacterRepository characterRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlayerHideout loadOrCreateHideout(Long userId) {
        PlayerHideout hideout = hideoutRepository.findByUserId(userId);
        if (hideout == null) {
            hideout = new PlayerHideout();
            hideout.setUserId(userId);
            hideout.setRubles(0L);
            hideout.setHideoutLevel(1);
            hideout.setSafeBoxSize(1);
            hideout.setFacilityLevels("{}");
            hideout.setStashItems(writeJson(starterItems()));
            hideout.setLoadoutPresets("[]");
            hideout.setInitialGearVersion(INITIAL_GEAR_VERSION);
            hideoutRepository.save(hideout);
            log.info("Created new hideout with starter gear for userId={}", userId);
            return hideout;
        }
        if (hideout.getInitialGearVersion() == null || hideout.getInitialGearVersion() < INITIAL_GEAR_VERSION) {
            hideout.setStashItems(appendItems(hideout.getStashItems(), starterItems()));
            hideout.setInitialGearVersion(INITIAL_GEAR_VERSION);
            hideoutRepository.save(hideout);
            log.info("Granted starter gear once to existing hideout userId={}", userId);
        }
        return hideout;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlayerCharacter loadOrCreateCharacter(Long userId) {
        PlayerCharacter character = characterRepository.findByUserId(userId);
        if (character == null) {
            character = new PlayerCharacter();
            character.setUserId(userId);
            character.setHealthMax(100);
            character.setStaminaMax(100);
            character.setCarryWeightMax(30);
            character.setSkills("{}");
            character.setStats("{}");
            characterRepository.save(character);
            log.info("Created new character for userId={}", userId);
        }
        return character;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlayerHideout syncHideout(Long userId, String changes, Integer baseVersion) {
        PlayerHideout current = hideoutRepository.findByUserId(userId);
        if (current == null) {
            current = loadOrCreateHideout(userId);
        }

        // 乐观锁校验
        if (baseVersion != null && !baseVersion.equals(current.getVersion())) {
            log.warn("Hideout version conflict: userId={}, clientVersion={}, serverVersion={}",
                    userId, baseVersion, current.getVersion());
            throw new GameException(GameErrorCode.SAVE_VERSION_CONFLICT);
        }

        // TODO: MVP1 阶段简化处理，直接保存变更 JSON
        // 后续应解析 changes JSON，逐项校验并更新
        hideoutRepository.save(current);

        return hideoutRepository.findByUserId(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlayerLoadout loadDeploymentLoadout(Long userId) {
        PlayerHideout hideout = loadOrCreateHideout(userId);
        JsonNode root;
        try {
            String stash = hideout.getStashItems();
            root = objectMapper.readTree(stash == null || stash.isBlank() ? EMPTY_ARRAY : stash);
        } catch (Exception e) {
            log.warn("Failed to parse hideout stash for deployment: userId={}", userId, e);
            return new PlayerLoadout(List.of());
        }
        if (!(root instanceof ArrayNode array)) {
            return new PlayerLoadout(List.of());
        }
        List<PlayerLoadout.DeployedWeapon> selected = new ArrayList<>();
        Set<String> usedItemCodes = new HashSet<>();
        List<String> weaponPriority = CombatConfig.defaults().defaultLoadout();
        for (String weaponCode : weaponPriority) {
            if (selected.size() >= MAX_DEPLOYED_WEAPONS) {
                break;
            }
            for (JsonNode item : array) {
                if (!weaponCode.equals(item.path("itemId").asText(""))) {
                    continue;
                }
                String itemCode = itemInstanceCode(item);
                if (itemCode.isBlank() || !usedItemCodes.add(itemCode)) {
                    continue;
                }
                selected.add(new PlayerLoadout.DeployedWeapon(weaponCode, itemCode));
                break;
            }
        }
        return new PlayerLoadout(selected);
    }

    private List<ItemInstance> starterItems() {
        LootConfig loot = LootConfig.defaults();
        return List.of(
                starterItem(loot, CombatConfig.AK74M, "starter-ak74m-1"),
                starterItem(loot, CombatConfig.AK74M, "starter-ak74m-2"),
                starterItem(loot, CombatConfig.PM, "starter-pm-1"),
                starterItem(loot, CombatConfig.PM, "starter-pm-2"),
                starterItem(loot, "bandage", "starter-bandage-1"),
                starterItem(loot, "bandage", "starter-bandage-2"));
    }

    private ItemInstance starterItem(LootConfig loot, String itemId, String itemInstanceCode) {
        var def = loot.item(itemId);
        return new ItemInstance(itemInstanceCode, def.id(), def.name(), def.category(), def.weight(),
                def.gridWidth(), def.gridHeight(), List.of());
    }

    private String itemInstanceCode(JsonNode item) {
        String code = item.path("itemInstanceCode").asText("");
        if (code.isBlank()) {
            code = item.path("id").asText("");
        }
        return code;
    }

    private String appendItems(String existingJson, List<ItemInstance> items) {
        ArrayNode array;
        try {
            JsonNode node = existingJson == null || existingJson.isBlank()
                    ? objectMapper.readTree(EMPTY_ARRAY) : objectMapper.readTree(existingJson);
            array = node instanceof ArrayNode existingArray ? existingArray : objectMapper.createArrayNode();
        } catch (Exception e) {
            array = objectMapper.createArrayNode();
        }
        for (ItemInstance item : items) {
            array.add(objectMapper.valueToTree(item));
        }
        return writeJson(array);
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize hideout json", e);
        }
    }
}
