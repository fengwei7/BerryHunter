package com.berry.backend.modules.game.simulation.component;

import com.berry.backend.modules.game.simulation.item.ItemInstance;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 玩家背包：物品列表 + 容量/重量上限（不含业务判断）。
 */
@Data
public class InventoryComponent {
    private List<ItemInstance> items = new ArrayList<>();
    private int maxSlots;
    private double maxWeight;
}
