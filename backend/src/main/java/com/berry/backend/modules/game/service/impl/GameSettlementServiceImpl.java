package com.berry.backend.modules.game.service.impl;

import com.berry.backend.modules.game.entity.PlayerCharacter;
import com.berry.backend.modules.game.entity.PlayerHideout;
import com.berry.backend.modules.game.entity.RaidLog;
import com.berry.backend.modules.game.enums.RaidLogStatus;
import com.berry.backend.modules.game.repository.PlayerCharacterRepository;
import com.berry.backend.modules.game.repository.PlayerHideoutRepository;
import com.berry.backend.modules.game.repository.RaidLogRepository;
import com.berry.backend.modules.game.service.GameSaveService;
import com.berry.backend.modules.game.service.GameSettlementService;
import com.berry.backend.modules.game.simulation.item.ItemInstance;
import com.berry.backend.modules.game.simulation.protocol.RaidStatus;
import com.berry.backend.modules.game.simulation.protocol.RoomEndedEvent;
import com.berry.backend.modules.system.entity.SysUser;
import com.berry.backend.modules.system.repository.SysUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 战局结算持久化：幂等写 raid_log、把带出物品（含狗牌纪念收藏）写入藏身处、更新统计。
 * 狗牌不参与永久属性成长（属性仅在局内战局中生效）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GameSettlementServiceImpl implements GameSettlementService {

    private static final String STATS_TOTAL_RAIDS = "totalRaids";
    private static final String STATS_DEATHS = "deaths";
    private static final String EMPTY_OBJECT = "{}";
    private static final String EMPTY_ARRAY = "[]";

    private final GameSaveService gameSaveService;
    private final SysUserRepository sysUserRepository;
    private final RaidLogRepository raidLogRepository;
    private final PlayerHideoutRepository hideoutRepository;
    private final PlayerCharacterRepository characterRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void settle(RoomEndedEvent event) {
        if (event == null || event.raidCode() == null) {
            return;
        }
        SysUser user = sysUserRepository.findByCode(event.userCode());
        if (user == null) {
            log.warn("Settlement skipped, user not found: userCode={}, raidCode={}",
                    event.userCode(), event.raidCode());
            return;
        }
        if (raidLogRepository.findByUserIdAndRaidCode(user.getId(), event.raidCode()) != null) {
            log.debug("Raid settlement already applied: userId={}, raidCode={}",
                    user.getId(), event.raidCode());
            return;
        }
        RaidStatus raidStatus = RaidStatus.fromWire(event.result().status()).orElse(RaidStatus.ABORTED);
        LocalDateTime now = LocalDateTime.now();
        RaidLog logEntity = new RaidLog();
        logEntity.setUserId(user.getId());
        logEntity.setRaidCode(event.raidCode());
        logEntity.setMapId(event.mapTemplateCode());
        logEntity.setMapSeed(event.mapSeed());
        logEntity.setDurationSeconds(event.result().durationSeconds());
        logEntity.setStatus(RaidLogStatus.fromRaidStatus(raidStatus));
        logEntity.setKillsAi(event.result().killsAi());
        logEntity.setKillsPlayer(0);
        logEntity.setLootValue(0L);
        logEntity.setLootItems(writeJson(event.result().extractedItems()));
        logEntity.setLostItems(writeJson(event.result().lostItems()));
        logEntity.setExpGained(EMPTY_OBJECT);
        logEntity.setConfigVersion(event.configVersion());
        logEntity.setLayoutHash(event.layoutHash());
        logEntity.setMapMode(event.mapMode());
        logEntity.setCreateTime(now);
        logEntity.setUpdateTime(now);
        raidLogRepository.save(logEntity);

        PlayerHideout hideout = gameSaveService.loadOrCreateHideout(user.getId());
        String stashJson = hideout.getStashItems();
        boolean stashChanged = false;
        boolean lostDeployedWeapons = raidStatus == RaidStatus.DIED || raidStatus == RaidStatus.MISSING;
        if (lostDeployedWeapons && !event.deployedWeaponCodes().isEmpty()) {
            stashJson = removeStashItems(stashJson, event.deployedWeaponCodes());
            stashChanged = true;
        }
        List<ItemInstance> extractedToStore = event.result().extractedItems().stream()
                .filter(item -> !event.deployedAmmoRemaining().containsKey(item.itemInstanceCode()))
                .toList();
        if (!extractedToStore.isEmpty()) {
            stashJson = appendStashItems(stashJson, extractedToStore);
            stashChanged = true;
        }
        boolean retainedItems = raidStatus != RaidStatus.DIED && raidStatus != RaidStatus.MISSING;
        if (retainedItems && !event.deployedWeaponDurability().isEmpty()) {
            String updatedStash = updateStashWeaponDurability(stashJson,
                    event.deployedWeaponDurability());
            if (!updatedStash.equals(stashJson)) {
                stashJson = updatedStash;
                stashChanged = true;
            }
        }
        if (retainedItems && !event.deployedAmmoRemaining().isEmpty()) {
            String updatedStash = updateStashAmmoCounts(stashJson, event.deployedAmmoRemaining());
            if (!updatedStash.equals(stashJson)) {
                stashJson = updatedStash;
                stashChanged = true;
            }
        }
        if (stashChanged) {
            hideout.setStashItems(stashJson);
            hideoutRepository.save(hideout);
        }
        PlayerCharacter character = gameSaveService.loadOrCreateCharacter(user.getId());
        character.setStats(updateStats(character.getStats(), raidStatus));
        characterRepository.save(character);
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value == null ? List.of() : value);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize settlement json", e);
        }
    }

    private String removeStashItems(String existingJson, List<String> itemInstanceCodes) {
        Set<String> removeCodes = Set.copyOf(itemInstanceCodes);
        ArrayNode array;
        try {
            JsonNode node = existingJson == null || existingJson.isBlank()
                    ? objectMapper.readTree(EMPTY_ARRAY) : objectMapper.readTree(existingJson);
            if (node instanceof ArrayNode existingArray) {
                array = existingArray;
            } else {
                array = objectMapper.createArrayNode();
            }
        } catch (Exception e) {
            array = objectMapper.createArrayNode();
        }
        ArrayNode kept = objectMapper.createArrayNode();
        for (JsonNode item : array) {
            String code = item.path("itemInstanceCode").asText("");
            if (code.isBlank()) {
                code = item.path("id").asText("");
            }
            if (!removeCodes.contains(code)) {
                kept.add(item);
            }
        }
        try {
            return objectMapper.writeValueAsString(kept);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize stash items", e);
        }
    }

    private String updateStashAmmoCounts(String existingJson, java.util.Map<String, Integer> ammoRemaining) {
        ArrayNode array;
        try {
            JsonNode node = existingJson == null || existingJson.isBlank()
                    ? objectMapper.readTree(EMPTY_ARRAY) : objectMapper.readTree(existingJson);
            if (node instanceof ArrayNode existingArray) {
                array = existingArray;
            } else {
                array = objectMapper.createArrayNode();
            }
        } catch (Exception e) {
            array = objectMapper.createArrayNode();
        }
        boolean changed = false;
        for (int i = array.size() - 1; i >= 0; i--) {
            JsonNode item = array.get(i);
            String code = item.path("itemInstanceCode").asText("");
            if (code.isBlank()) {
                code = item.path("id").asText("");
            }
            Integer remaining = ammoRemaining.get(code);
            if (remaining == null) {
                continue;
            }
            if (remaining <= 0) {
                array.remove(i);
                changed = true;
            } else if (item instanceof ObjectNode objectNode) {
                objectNode.put("count", remaining);
                changed = true;
            }
        }
        if (!changed) {
            return existingJson;
        }
        try {
            return objectMapper.writeValueAsString(array);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize stash items", e);
        }
    }

    private String updateStashWeaponDurability(String existingJson, java.util.Map<String, Double> durabilityByCode) {
        ArrayNode array;
        try {
            JsonNode node = existingJson == null || existingJson.isBlank()
                    ? objectMapper.readTree(EMPTY_ARRAY) : objectMapper.readTree(existingJson);
            if (node instanceof ArrayNode existingArray) {
                array = existingArray;
            } else {
                array = objectMapper.createArrayNode();
            }
        } catch (Exception e) {
            array = objectMapper.createArrayNode();
        }
        boolean changed = false;
        for (JsonNode item : array) {
            String code = item.path("itemInstanceCode").asText("");
            if (code.isBlank()) {
                code = item.path("id").asText("");
            }
            Double durability = durabilityByCode.get(code);
            if (durability != null && item instanceof ObjectNode objectNode) {
                double rounded = Math.round(durability * 100.0) / 100.0;
                objectNode.put("durability", rounded);
                changed = true;
            }
        }
        if (!changed) {
            return existingJson;
        }
        try {
            return objectMapper.writeValueAsString(array);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize stash items", e);
        }
    }

    private String appendStashItems(String existingJson, List<ItemInstance> extractedItems) {
        ArrayNode array;
        try {
            JsonNode node = existingJson == null || existingJson.isBlank()
                    ? objectMapper.readTree(EMPTY_ARRAY) : objectMapper.readTree(existingJson);
            if (node instanceof ArrayNode existingArray) {
                array = existingArray;
            } else {
                array = objectMapper.createArrayNode();
            }
        } catch (Exception e) {
            array = objectMapper.createArrayNode();
        }
        for (ItemInstance item : extractedItems) {
            array.add(objectMapper.valueToTree(item));
        }
        try {
            return objectMapper.writeValueAsString(array);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize stash items", e);
        }
    }

    private String updateStats(String existingJson, RaidStatus status) {
        ObjectNode node;
        try {
            JsonNode parsed = existingJson == null || existingJson.isBlank()
                    ? objectMapper.readTree(EMPTY_OBJECT) : objectMapper.readTree(existingJson);
            if (parsed instanceof ObjectNode objectNode) {
                node = objectNode;
            } else {
                node = objectMapper.createObjectNode();
            }
        } catch (Exception e) {
            node = objectMapper.createObjectNode();
        }
        int totalRaids = node.path(STATS_TOTAL_RAIDS).asInt(0) + 1;
        int deaths = node.path(STATS_DEATHS).asInt(0) + (status == RaidStatus.DIED ? 1 : 0);
        node.put(STATS_TOTAL_RAIDS, totalRaids);
        node.put(STATS_DEATHS, deaths);
        try {
            return objectMapper.writeValueAsString(node);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize character stats", e);
        }
    }
}
