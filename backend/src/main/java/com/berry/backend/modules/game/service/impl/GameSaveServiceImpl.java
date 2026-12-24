package com.berry.backend.modules.game.service.impl;

import com.berry.backend.modules.game.entity.PlayerCharacter;
import com.berry.backend.modules.game.entity.PlayerHideout;
import com.berry.backend.modules.game.exception.GameErrorCode;
import com.berry.backend.modules.game.exception.GameException;
import com.berry.backend.modules.game.repository.PlayerCharacterRepository;
import com.berry.backend.modules.game.repository.PlayerHideoutRepository;
import com.berry.backend.modules.game.service.GameConfigService;
import com.berry.backend.modules.game.service.GameSaveService;
import com.berry.backend.modules.game.simulation.combat.ArmorConfig;
import com.berry.backend.modules.game.simulation.combat.CombatConfig;
import com.berry.backend.modules.game.simulation.combat.PlayerLoadout;
import com.berry.backend.modules.game.simulation.combat.WeaponModConfig;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import com.berry.backend.modules.game.simulation.item.ItemInstance;
import com.berry.backend.modules.game.simulation.item.LootConfig;
import com.berry.backend.modules.game.simulation.trader.TraderConfig;
import com.berry.backend.modules.game.vo.TraderCatalogVO;
import com.berry.backend.modules.game.vo.TraderGoodVO;
import com.berry.backend.modules.game.vo.WeaponDurabilityVO;
import com.berry.backend.modules.game.vo.WeaponModVO;
import com.berry.backend.modules.game.vo.WorkbenchCatalogVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 游戏存档服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GameSaveServiceImpl implements GameSaveService {

    private static final int MAX_DEPLOYED_WEAPONS = 2;
    private static final int MAX_STASH_ITEMS = 200;
    private static final String EMPTY_ARRAY = "[]";

    private final PlayerHideoutRepository hideoutRepository;
    private final PlayerCharacterRepository characterRepository;
    private final ObjectMapper objectMapper;
    private final GameConfigService gameConfigService;

    private record SelectedLoadout(List<PlayerLoadout.DeployedWeapon> weapons,
                                   PlayerLoadout.DeployedArmor armor) {
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlayerHideout loadOrCreateHideout(Long userId) {
        PlayerHideout hideout = hideoutRepository.findByUserId(userId);
        if (hideout == null) {
            hideout = new PlayerHideout();
            hideout.setUserId(userId);
            hideout.setRubles(5000L);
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
        ConfigSnapshot snapshot = gameConfigService.loadSnapshot();
        CombatConfig combatConfig = snapshot.combatConfig();
        LootConfig lootConfig = snapshot.lootConfig();
        SelectedLoadout selected = selectFromActivePreset(
                hideout.getLoadoutPresets(), array, combatConfig);
        if (selected.weapons().isEmpty()) {
            selected = selectAutoByPriority(array, combatConfig);
        }
        List<PlayerLoadout.DeployedAmmo> ammos = selectAmmo(
                array, selected.weapons(), combatConfig, lootConfig);
        return new PlayerLoadout(selected.weapons(), selected.armor(), ammos);
    }

    private SelectedLoadout selectFromActivePreset(String presetsJson, ArrayNode stash,
                                                   CombatConfig combatConfig) {
        if (presetsJson == null || presetsJson.isBlank()) {
            return new SelectedLoadout(List.of(), null);
        }
        JsonNode presets;
        try {
            presets = objectMapper.readTree(presetsJson);
        } catch (Exception e) {
            return new SelectedLoadout(List.of(), null);
        }
        if (!(presets instanceof ArrayNode presetArray)) {
            return new SelectedLoadout(List.of(), null);
        }
        for (JsonNode preset : presetArray) {
            if (!"active".equals(preset.path("id").asText(""))) {
                continue;
            }
            JsonNode items = preset.path("items");
            if (!items.isArray()) {
                return new SelectedLoadout(List.of(), null);
            }
            List<PlayerLoadout.DeployedWeapon> selected = new ArrayList<>();
            PlayerLoadout.DeployedArmor armor = null;
            Set<String> usedItemCodes = new HashSet<>();
            for (JsonNode entry : items) {
                String requestedCode = entry.path("id").asText("");
                if (requestedCode.isBlank()) {
                    requestedCode = entry.path("itemInstanceCode").asText("");
                }
                String requestedItem = entry.path("itemId").asText("");
                JsonNode matched = findStashItem(stash, requestedCode, requestedItem);
                if (matched == null) {
                    continue;
                }
                String itemId = matched.path("itemId").asText("");
                String itemCode = itemInstanceCode(matched);
                if (itemCode.isBlank() || !usedItemCodes.add(itemCode)) {
                    continue;
                }
                if (combatConfig.hasWeapon(itemId) && selected.size() < MAX_DEPLOYED_WEAPONS) {
                    selected.add(new PlayerLoadout.DeployedWeapon(itemId, itemCode,
                            itemMods(matched), itemDurability(matched, combatConfig)));
                } else if (combatConfig.hasArmor(itemId) && armor == null) {
                    ArmorConfig armorConfig = combatConfig.armor(itemId);
                    armor = new PlayerLoadout.DeployedArmor(itemId, itemCode,
                            itemDurabilityValue(matched, armorConfig.maxDurability()));
                }
            }
            return new SelectedLoadout(selected, armor);
        }
        return new SelectedLoadout(List.of(), null);
    }

    private JsonNode findStashItem(ArrayNode stash, String itemCode, String itemId) {
        for (JsonNode item : stash) {
            if (!itemCode.isBlank() && !itemCode.equals(itemInstanceCode(item))) {
                continue;
            }
            String actualItemId = item.path("itemId").asText("");
            if (!itemId.isBlank() && !itemId.equals(actualItemId)) {
                continue;
            }
            if (actualItemId.isBlank()) {
                continue;
            }
            return item;
        }
        return null;
    }

    private SelectedLoadout selectAutoByPriority(ArrayNode stash, CombatConfig combatConfig) {
        List<PlayerLoadout.DeployedWeapon> selected = new ArrayList<>();
        Set<String> usedItemCodes = new HashSet<>();
        for (String weaponCode : combatConfig.defaultLoadout()) {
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
                selected.add(new PlayerLoadout.DeployedWeapon(weaponCode, itemCode,
                        itemMods(item), itemDurability(item, combatConfig)));
                break;
            }
        }
        PlayerLoadout.DeployedArmor armor = null;
        for (JsonNode item : stash) {
            String itemId = item.path("itemId").asText("");
            if (!combatConfig.hasArmor(itemId)) {
                continue;
            }
            String itemCode = itemInstanceCode(item);
            if (itemCode.isBlank() || usedItemCodes.contains(itemCode)) {
                continue;
            }
            ArmorConfig armorConfig = combatConfig.armor(itemId);
            armor = new PlayerLoadout.DeployedArmor(itemId, itemCode,
                    itemDurabilityValue(item, armorConfig.maxDurability()));
            break;
        }
        return new SelectedLoadout(selected, armor);
    }

    private List<PlayerLoadout.DeployedAmmo> selectAmmo(ArrayNode stash,
                                                        List<PlayerLoadout.DeployedWeapon> weapons,
                                                        CombatConfig combatConfig,
                                                        LootConfig lootConfig) {
        if (weapons.isEmpty()) {
            return List.of();
        }
        Set<String> calibers = new HashSet<>();
        for (PlayerLoadout.DeployedWeapon weapon : weapons) {
            calibers.add(combatConfig.caliberForWeapon(weapon.weaponCode()));
        }
        List<PlayerLoadout.DeployedAmmo> ammos = new ArrayList<>();
        Set<String> usedCodes = new HashSet<>();
        for (JsonNode item : stash) {
            String itemId = item.path("itemId").asText("");
            boolean compatibleAmmo = combatConfig.hasAmmo(itemId)
                    && calibers.contains(combatConfig.ammo(itemId).caliber());
            boolean medicalItem = lootConfig.items().containsKey(itemId)
                    && lootConfig.item(itemId).category() == com.berry.backend.modules.game.simulation.item.ItemCategory.MEDICAL;
            if (!compatibleAmmo && !medicalItem) {
                continue;
            }
            String itemCode = itemInstanceCode(item);
            if (itemCode.isBlank() || !usedCodes.add(itemCode)) {
                continue;
            }
            JsonNode countNode = item.path("count");
            int count = countNode.isNumber() ? Math.max(1, countNode.asInt()) : 1;
            ammos.add(new PlayerLoadout.DeployedAmmo(itemId, itemCode, count));
        }
        return ammos;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TraderCatalogVO traderCatalog(Long userId) {
        PlayerHideout hideout = loadOrCreateHideout(userId);
        ConfigSnapshot config = gameConfigService.loadSnapshot();
        LootConfig loot = config.lootConfig();
        TraderConfig trader = config.traderConfig();
        List<TraderGoodVO> goods = new java.util.ArrayList<>();
        for (TraderConfig.Good good : trader.goods().values()) {
            String name = loot.items().containsKey(good.itemId())
                    ? loot.item(good.itemId()).name() : good.itemId();
            String category = loot.items().containsKey(good.itemId())
                    ? loot.item(good.itemId()).category().name() : "";
            goods.add(new TraderGoodVO(good.itemId(), name, category, good.buyPrice(), good.sellPrice()));
        }
        return new TraderCatalogVO(hideout.getRubles() == null ? 0L : hideout.getRubles(), goods);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlayerHideout buyFromTrader(Long userId, String itemId) {
        PlayerHideout hideout = loadOrCreateHideout(userId);
        ConfigSnapshot config = gameConfigService.loadSnapshot();
        TraderConfig.Good good = config.traderConfig().good(itemId);
        if (good == null || good.buyPrice() <= 0 || !config.lootConfig().items().containsKey(itemId)) {
            throw new GameException(GameErrorCode.TRADE_NOT_ALLOWED);
        }
        long rubles = hideout.getRubles() == null ? 0L : hideout.getRubles();
        if (rubles < good.buyPrice()) {
            throw new GameException(GameErrorCode.INSUFFICIENT_FUNDS);
        }
        ArrayNode stash = readJsonArray(hideout.getStashItems());
        if (stash.size() >= MAX_STASH_ITEMS) {
            throw new GameException(GameErrorCode.INVENTORY_FULL);
        }
        var def = config.lootConfig().item(itemId);
        int amount = def.category() == com.berry.backend.modules.game.simulation.item.ItemCategory.AMMO
                ? config.lootConfig().ammoRoundsPerItem() : 1;
        ItemInstance bought = new ItemInstance("trade-" + UUID.randomUUID(), def.id(), def.name(),
                def.category(), def.weight(), def.gridWidth(), def.gridHeight(), List.of(), amount);
        stash.add(objectMapper.valueToTree(bought));
        hideout.setStashItems(writeJson(stash));
        hideout.setRubles(rubles - good.buyPrice());
        hideoutRepository.save(hideout);
        return hideout;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlayerHideout sellToTrader(Long userId, String itemInstanceCode) {
        PlayerHideout hideout = loadOrCreateHideout(userId);
        TraderConfig trader = gameConfigService.loadSnapshot().traderConfig();
        ArrayNode stash = readJsonArray(hideout.getStashItems());
        int index = findStashIndex(stash, itemInstanceCode);
        if (index < 0) {
            throw new GameException(GameErrorCode.ITEM_NOT_FOUND);
        }
        JsonNode item = stash.get(index);
        TraderConfig.Good good = trader.good(item.path("itemId").asText(""));
        if (good == null || good.sellPrice() <= 0) {
            throw new GameException(GameErrorCode.TRADE_NOT_ALLOWED);
        }
        stash.remove(index);
        long rubles = hideout.getRubles() == null ? 0L : hideout.getRubles();
        hideout.setStashItems(writeJson(stash));
        hideout.setRubles(rubles + good.sellPrice());
        hideoutRepository.save(hideout);
        return hideout;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WorkbenchCatalogVO workbenchCatalog(Long userId) {
        PlayerHideout hideout = loadOrCreateHideout(userId);
        CombatConfig combat = gameConfigService.loadSnapshot().combatConfig();
        List<WeaponModVO> mods = new java.util.ArrayList<>();
        for (WeaponModConfig mod : combat.mods().values()) {
            mods.add(new WeaponModVO(mod.id(), mod.name(), mod.description(), mod.slot(),
                    List.copyOf(mod.allowedWeapons()), mod.costRubles(),
                    mod.damageDelta(), mod.magazineSizeDelta(), mod.reloadTicksDelta(),
                    mod.spreadDegreesDelta(), mod.spreadPerShotDegreesDelta(),
                    mod.maxSpreadDegreesDelta(), mod.recoilPerShotDegreesDelta(),
                    mod.maxRecoilDegreesDelta()));
        }
        List<WeaponDurabilityVO> weapons = new java.util.ArrayList<>();
        for (var weapon : combat.weapons().values()) {
            weapons.add(new WeaponDurabilityVO(weapon.id(), weapon.name(), weapon.maxDurability(),
                    weapon.repairCostPerPoint()));
        }
        List<com.berry.backend.modules.game.vo.ArmorDurabilityVO> armors = new java.util.ArrayList<>();
        for (var armor : combat.armors().values()) {
            armors.add(new com.berry.backend.modules.game.vo.ArmorDurabilityVO(armor.id(), armor.name(),
                    armor.armorClass(), armor.maxDurability(), armor.headProtection(),
                    armor.torsoProtection(), armor.repairCostPerPoint()));
        }
        return new WorkbenchCatalogVO(hideout.getRubles() == null ? 0L : hideout.getRubles(),
                mods, weapons, armors);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlayerHideout installWeaponMod(Long userId, String itemInstanceCode, String modId) {
        PlayerHideout hideout = loadOrCreateHideout(userId);
        CombatConfig combat = gameConfigService.loadSnapshot().combatConfig();
        if (!combat.hasMod(modId)) {
            throw new GameException(GameErrorCode.MOD_NOT_ALLOWED);
        }
        WeaponModConfig mod = combat.mod(modId);
        ArrayNode stash = readJsonArray(hideout.getStashItems());
        int index = findStashIndex(stash, itemInstanceCode);
        if (index < 0 || !(stash.get(index) instanceof ObjectNode weaponNode)) {
            throw new GameException(GameErrorCode.ITEM_NOT_FOUND);
        }
        String weaponId = weaponNode.path("itemId").asText("");
        if (!combat.hasWeapon(weaponId) || !mod.allowedWeapons().contains(weaponId)) {
            throw new GameException(GameErrorCode.MOD_NOT_ALLOWED);
        }
        ArrayNode mods = weaponNode.path("mods") instanceof ArrayNode existing ? existing : weaponNode.putArray("mods");
        for (JsonNode installedNode : mods) {
            String installedId = installedNode.asText("");
            if (installedId.equals(modId)) {
                throw new GameException(GameErrorCode.MOD_SLOT_OCCUPIED);
            }
            if (combat.hasMod(installedId) && combat.mod(installedId).slot().equals(mod.slot())) {
                throw new GameException(GameErrorCode.MOD_SLOT_OCCUPIED);
            }
        }
        long rubles = hideout.getRubles() == null ? 0L : hideout.getRubles();
        if (rubles < mod.costRubles()) {
            throw new GameException(GameErrorCode.INSUFFICIENT_FUNDS);
        }
        mods.add(modId);
        hideout.setStashItems(writeJson(stash));
        hideout.setRubles(rubles - mod.costRubles());
        hideoutRepository.save(hideout);
        return hideout;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlayerHideout removeWeaponMod(Long userId, String itemInstanceCode, String modId) {
        PlayerHideout hideout = loadOrCreateHideout(userId);
        ArrayNode stash = readJsonArray(hideout.getStashItems());
        int index = findStashIndex(stash, itemInstanceCode);
        if (index < 0 || !(stash.get(index) instanceof ObjectNode weaponNode)) {
            throw new GameException(GameErrorCode.ITEM_NOT_FOUND);
        }
        if (!(weaponNode.path("mods") instanceof ArrayNode mods)) {
            throw new GameException(GameErrorCode.MOD_NOT_ALLOWED);
        }
        boolean removed = false;
        for (int i = mods.size() - 1; i >= 0; i--) {
            if (modId.equals(mods.get(i).asText(""))) {
                mods.remove(i);
                removed = true;
            }
        }
        if (!removed) {
            throw new GameException(GameErrorCode.MOD_NOT_ALLOWED);
        }
        hideout.setStashItems(writeJson(stash));
        hideoutRepository.save(hideout);
        return hideout;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlayerHideout repairWeapon(Long userId, String itemInstanceCode) {
        PlayerHideout hideout = loadOrCreateHideout(userId);
        CombatConfig combat = gameConfigService.loadSnapshot().combatConfig();
        ArrayNode stash = readJsonArray(hideout.getStashItems());
        int index = findStashIndex(stash, itemInstanceCode);
        if (index < 0 || !(stash.get(index) instanceof ObjectNode itemNode)) {
            throw new GameException(GameErrorCode.ITEM_NOT_FOUND);
        }
        String itemId = itemNode.path("itemId").asText("");
        int maxDurability;
        double repairCostPerPoint;
        if (combat.hasWeapon(itemId)) {
            var weaponConfig = combat.weapon(itemId);
            maxDurability = weaponConfig.maxDurability();
            repairCostPerPoint = weaponConfig.repairCostPerPoint();
        } else if (combat.hasArmor(itemId)) {
            ArmorConfig armorConfig = combat.armor(itemId);
            maxDurability = armorConfig.maxDurability();
            repairCostPerPoint = armorConfig.repairCostPerPoint();
        } else {
            throw new GameException(GameErrorCode.ITEM_NOT_FOUND);
        }
        double current = itemDurabilityValue(itemNode, maxDurability);
        if (current >= maxDurability - 1e-6) {
            throw new GameException(GameErrorCode.WEAPON_NOT_DAMAGED);
        }
        long cost = (long) Math.ceil((maxDurability - current) * repairCostPerPoint);
        long rubles = hideout.getRubles() == null ? 0L : hideout.getRubles();
        if (rubles < cost) {
            throw new GameException(GameErrorCode.INSUFFICIENT_FUNDS);
        }
        itemNode.put("durability", (double) maxDurability);
        hideout.setStashItems(writeJson(stash));
        hideout.setRubles(rubles - cost);
        hideoutRepository.save(hideout);
        return hideout;
    }

    private double itemDurabilityValue(JsonNode item, int maxDurability) {
        JsonNode durability = item.path("durability");
        if (!durability.isNumber()) {
            return maxDurability;
        }
        return Math.max(0.0, Math.min(durability.asDouble(), maxDurability));
    }

    private double itemDurability(JsonNode item, CombatConfig combatConfig) {
        String weaponId = item.path("itemId").asText("");
        if (!combatConfig.hasWeapon(weaponId)) {
            return -1.0;
        }
        double max = combatConfig.weapon(weaponId).maxDurability();
        JsonNode durability = item.path("durability");
        if (!durability.isNumber()) {
            return max;
        }
        return Math.max(0.0, Math.min(durability.asDouble(), max));
    }

    private ArrayNode readJsonArray(String json) {
        try {
            JsonNode node = json == null || json.isBlank()
                    ? objectMapper.readTree(EMPTY_ARRAY) : objectMapper.readTree(json);
            if (node instanceof ArrayNode array) {
                return array;
            }
        } catch (Exception e) {
            log.warn("Failed to parse hideout array json", e);
        }
        return objectMapper.createArrayNode();
    }

    private int findStashIndex(ArrayNode stash, String itemInstanceCode) {
        if (itemInstanceCode == null || itemInstanceCode.isBlank()) {
            return -1;
        }
        for (int i = 0; i < stash.size(); i++) {
            JsonNode item = stash.get(i);
            if (itemInstanceCode.equals(itemInstanceCode(item))) {
                return i;
            }
        }
        return -1;
    }

    private List<String> itemMods(JsonNode item) {
        JsonNode mods = item.path("mods");
        if (!mods.isArray()) {
            return List.of();
        }
        List<String> result = new java.util.ArrayList<>();
        for (JsonNode mod : mods) {
            String id = mod.asText("");
            if (!id.isBlank()) {
                result.add(id);
            }
        }
        return List.copyOf(result);
    }

    private List<ItemInstance> starterItems() {
        LootConfig loot = gameConfigService.loadSnapshot().lootConfig();
        int rounds = loot.ammoRoundsPerItem();
        return List.of(
                starterItem(loot, CombatConfig.AK74M, "starter-ak74m-1", 1),
                starterItem(loot, CombatConfig.AK74M, "starter-ak74m-2", 1),
                starterItem(loot, CombatConfig.PM, "starter-pm-1", 1),
                starterItem(loot, CombatConfig.PM, "starter-pm-2", 1),
                starterItem(loot, "bandage", "starter-bandage-1", 1),
                starterItem(loot, "bandage", "starter-bandage-2", 1),
                starterItem(loot, "ammo_545", "starter-ammo545-1", rounds),
                starterItem(loot, "ammo_545", "starter-ammo545-2", rounds),
                starterItem(loot, "ammo_545", "starter-ammo545-3", rounds),
                starterItem(loot, "ammo_545_bp", "starter-ammo545-bp-1", rounds),
                starterItem(loot, "ammo_918", "starter-ammo918-1", rounds),
                starterItem(loot, "ammo_918", "starter-ammo918-2", rounds),
                starterItem(loot, "armor_vest", "starter-armor-vest-1", 1),
                starterItem(loot, "helmet_scav", "starter-helmet-scav-1", 1),
                starterItem(loot, "backpack_scav", "starter-backpack-1", 1));
    }

    private ItemInstance starterItem(LootConfig loot, String itemId, String itemInstanceCode, int count) {
        var def = loot.item(itemId);
        return new ItemInstance(itemInstanceCode, def.id(), def.name(), def.category(), def.weight(),
                def.gridWidth(), def.gridHeight(), List.of(), count);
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
