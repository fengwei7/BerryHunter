package com.berry.backend.modules.game.simulation.component;

import com.berry.backend.modules.game.simulation.item.ItemInstance;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 容器组件：服务端权威维护搜索状态与物品。
 */
@Data
public class ContainerComponent {
    private String containerCode;
    private String containerType;
    private String lootTableId;
    private ContainerState state = ContainerState.UNSEARCHED;
    private int searchTicksRemaining;
    private int itemLevel = 1;
    private List<ItemInstance> items = new ArrayList<>();
}
