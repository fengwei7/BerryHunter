package com.berry.backend.modules.game.simulation.stat;

import com.berry.backend.modules.game.simulation.affix.AffixConfig;
import com.berry.backend.modules.game.simulation.affix.AffixInstance;
import com.berry.backend.modules.game.simulation.affix.AffixStatValue;
import com.berry.backend.modules.game.simulation.component.InventoryComponent;
import com.berry.backend.modules.game.simulation.component.StatComponent;
import com.berry.backend.modules.game.simulation.item.ItemInstance;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 玩家属性计算：基础属性 + 背包物品词条（含狗牌）→ StatComponent 最终字段。
 */
public final class PlayerStatCalculator {

    private PlayerStatCalculator() {
    }

    public static void recompute(StatComponent component, InventoryComponent inventory, AffixConfig affixConfig) {
        List<Modifier> modifiers = new ArrayList<>();
        if (inventory != null && inventory.getItems() != null) {
            for (ItemInstance item : inventory.getItems()) {
                for (AffixInstance affix : item.affixes()) {
                    int index = 0;
                    for (AffixStatValue stat : affix.stats()) {
                        String sourceId = item.itemInstanceCode() + ":" + affix.affixId() + ":" + index++;
                        modifiers.add(new Modifier(sourceId, stat.statKey(), stat.op(), stat.group(),
                                stat.value(), 0));
                    }
                }
            }
        }
        Map<StatKey, Double> base = StatSnapshot.defaultBase();
        StatSnapshot snapshot = StatEngine.compute(base, modifiers);
        double moveMultiplier = snapshot.value(StatKey.MOVE_SPEED_MULTIPLIER);
        component.setWalkSpeed(snapshot.value(StatKey.WALK_SPEED) * moveMultiplier);
        component.setSprintSpeed(snapshot.value(StatKey.SPRINT_SPEED) * moveMultiplier);
        component.setCrouchSpeed(snapshot.value(StatKey.CROUCH_SPEED) * moveMultiplier);
        component.setJumpSpeed(snapshot.value(StatKey.JUMP_SPEED) * moveMultiplier);
        component.setDamageMultiplier(snapshot.value(StatKey.DAMAGE_MULTIPLIER));
        component.setLootSpeed(snapshot.value(StatKey.LOOT_SPEED));
        if (inventory != null) {
            inventory.setMaxWeight(snapshot.value(StatKey.CARRY_WEIGHT));
        }
    }
}
