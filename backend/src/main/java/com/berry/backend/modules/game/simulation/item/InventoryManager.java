package com.berry.backend.modules.game.simulation.item;

import com.berry.backend.modules.game.simulation.component.InventoryComponent;

/**
 * 背包容量/重量校验辅助。
 */
public final class InventoryManager {

    private InventoryManager() {
    }

    public static double totalWeight(InventoryComponent inventory) {
        double total = 0.0;
        for (ItemInstance item : inventory.getItems()) {
            total += item.weight();
        }
        return total;
    }

    public static boolean canAdd(InventoryComponent inventory, ItemInstance item) {
        if (inventory == null || item == null) {
            return false;
        }
        if (inventory.getItems().size() >= inventory.getMaxSlots()) {
            return false;
        }
        return totalWeight(inventory) + item.weight() <= inventory.getMaxWeight() + 1e-6;
    }

    public static boolean add(InventoryComponent inventory, ItemInstance item) {
        if (!canAdd(inventory, item)) {
            return false;
        }
        inventory.getItems().add(item);
        return true;
    }

    public static ItemInstance findByCode(InventoryComponent inventory, String itemInstanceCode) {
        if (inventory == null || itemInstanceCode == null) {
            return null;
        }
        for (ItemInstance item : inventory.getItems()) {
            if (item.itemInstanceCode().equals(itemInstanceCode)) {
                return item;
            }
        }
        return null;
    }
}
