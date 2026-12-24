package com.berry.backend.modules.game.service.impl;

import com.berry.backend.modules.game.entity.PlayerCharacter;
import com.berry.backend.modules.game.entity.PlayerHideout;
import com.berry.backend.modules.game.exception.GameErrorCode;
import com.berry.backend.modules.game.exception.GameException;
import com.berry.backend.modules.game.repository.PlayerCharacterRepository;
import com.berry.backend.modules.game.repository.PlayerHideoutRepository;
import com.berry.backend.modules.game.service.GameConfigService;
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

    private static final int MAX_DEPLOYED_WEAPONS = 2;
    private static final String EMPTY_ARRAY = "[]";

    private final PlayerHideoutRepository hideoutRepository;
    private final PlayerCharacterRepository characterRepository;
    private final ObjectMapper objectMapper;
    private final GameConfigService gameConfigService;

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
            hideoutRepository.save(hideout);
            log.info("Created new hideout with starter gear for userId={}", userId);
            return hideout;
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

        applyHideoutChanges(userId, current, changes);
        hideoutRepository.save(current);

        return hideoutRepository.findByUserId(userId);
    }

    private void applyHideoutChanges(Long userId, PlayerHideout hideout, String changesJson) {
        if (changesJson == null || changesJson.isBlank()) {
            return;
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(changesJson);
        } catch (Exception e) {
            throw new GameException(GameErrorCode.SAVE_INVALID_DATA);
        }
        if (!(root instanceof tools.jackson.databind.node.ObjectNode)) {
            throw new GameException(GameErrorCode.SAVE_INVALID_DATA);
        }
        if (root.has("rubles")) {
            JsonNode node = root.get("rubles");
            if (!node.isNumber() || node.asLong() < 0) {
                throw new GameException(GameErrorCode.SAVE_INVALID_DATA);
            }
            hideout.setRubles(node.asLong());
        }
        if (root.has("hideoutLevel")) {
            JsonNode node = root.get("hideoutLevel");
            if (!node.isNumber() || node.asInt() < 1) {
                throw new GameException(GameErrorCode.SAVE_INVALID_DATA);
            }
            hideout.setHideoutLevel(node.asInt());
        }
        if (root.has("safeBoxSize")) {
            JsonNode node = root.get("safeBoxSize");
            if (!node.isNumber() || node.asInt() < 1) {
                throw new GameException(GameErrorCode.SAVE_INVALID_DATA);
            }
            hideout.setSafeBoxSize(node.asInt());
        }
        if (root.has("facilityLevels")) {
            JsonNode node = root.get("facilityLevels");
            if (!node.isObject()) {
                throw new GameException(GameErrorCode.SAVE_INVALID_DATA);
            }
            for (var entry : node.properties()) {
                if (!entry.getValue().isNumber() || entry.getValue().asInt() < 0) {
                    throw new GameException(GameErrorCode.SAVE_INVALID_DATA);
                }
            }
            hideout.setFacilityLevels(writeJson(node));
        }
        if (root.has("stash")) {
            JsonNode node = root.get("stash");
            if (!node.isArray()) {
                throw new GameException(GameErrorCode.SAVE_INVALID_DATA);
            }
            for (JsonNode item : node) {
                if (!item.isObject() || (item.path("itemId").asText("").isBlank()
                        && item.path("id").asText("").isBlank())) {
                    throw new GameException(GameErrorCode.SAVE_INVALID_DATA);
                }
            }
            hideout.setStashItems(writeJson(node));
        }
        if (root.has("loadoutPresets")) {
            JsonNode node = root.get("loadoutPresets");
            if (!node.isArray()) {
                throw new GameException(GameErrorCode.SAVE_INVALID_DATA);
            }
            for (JsonNode preset : node) {
                if (!preset.isObject() || preset.path("id").asText("").isBlank()
                        || !preset.path("items").isArray()) {
                    throw new GameException(GameErrorCode.SAVE_INVALID_DATA);
                }
            }
            hideout.setLoadoutPresets(writeJson(node));
        }
        log.debug("Hideout sync applied: userId={}, fields={}", userId, root.properties().size());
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
        var combatConfig = gameConfigService.loadSnapshot().combatConfig();
        List<PlayerLoadout.DeployedWeapon> selected = selectFromActivePreset(
                hideout.getLoadoutPresets(), array, combatConfig);
        if (selected.isEmpty()) {
            selected = selectAutoByPriority(array, combatConfig.defaultLoadout());
        }
        return new PlayerLoadout(selected);
    }

    private List<PlayerLoadout.DeployedWeapon> selectFromActivePreset(String presetsJson,
                                                                     ArrayNode stash,
                                                                     CombatConfig combatConfig) {
        if (presetsJson == null || presetsJson.isBlank()) {
            return List.of();
        }
        JsonNode presets;
        try {
            presets = objectMapper.readTree(presetsJson);
        } catch (Exception e) {
            return List.of();
        }
        if (!(presets instanceof ArrayNode presetArray)) {
            return List.of();
        }
        for (JsonNode preset : presetArray) {
            if (!"active".equals(preset.path("id").asText(""))) {
                continue;
            }
            JsonNode items = preset.path("items");
            if (!items.isArray()) {
                return List.of();
            }
            List<PlayerLoadout.DeployedWeapon> selected = new ArrayList<>();
            Set<String> usedItemCodes = new HashSet<>();
            for (JsonNode entry : items) {
                if (selected.size() >= MAX_DEPLOYED_WEAPONS) {
                    break;
                }
                String requestedCode = entry.path("id").asText("");
                if (requestedCode.isBlank()) {
                    requestedCode = entry.path("itemInstanceCode").asText("");
                }
                String requestedWeapon = entry.path("itemId").asText("");
                JsonNode matched = findStashItem(stash, requestedCode, requestedWeapon);
                if (matched == null) {
                    continue;
                }
                String weaponCode = matched.path("itemId").asText("");
                String itemCode = itemInstanceCode(matched);
                if (!combatConfig.hasWeapon(weaponCode) || itemCode.isBlank()
                        || !usedItemCodes.add(itemCode)) {
                    continue;
                }
                selected.add(new PlayerLoadout.DeployedWeapon(weaponCode, itemCode));
            }
            return selected;
        }
        return List.of();
    }

    private JsonNode findStashItem(ArrayNode stash, String itemCode, String weaponCode) {
        for (JsonNode item : stash) {
            if (!itemCode.isBlank() && !itemCode.equals(itemInstanceCode(item))) {
                continue;
            }
            String itemId = item.path("itemId").asText("");
            if (!weaponCode.isBlank() && !weaponCode.equals(itemId)) {
                continue;
            }
            if (itemId.isBlank()) {
                continue;
            }
            return item;
        }
        return null;
    }

    private List<PlayerLoadout.DeployedWeapon> selectAutoByPriority(ArrayNode stash, List<String> weaponPriority) {
        List<PlayerLoadout.DeployedWeapon> selected = new ArrayList<>();
        Set<String> usedItemCodes = new HashSet<>();
        for (String weaponCode : weaponPriority) {
            if (selected.size() >= MAX_DEPLOYED_WEAPONS) {
                break;
            }
            for (JsonNode item : stash) {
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
        return selected;
    }

    private List<ItemInstance> starterItems() {
        LootConfig loot = gameConfigService.loadSnapshot().lootConfig();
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

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize hideout json", e);
        }
    }
}
