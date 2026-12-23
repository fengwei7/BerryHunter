package com.berry.backend.modules.game.simulation.system;

import com.berry.backend.modules.game.simulation.affix.AffixConfig;
import com.berry.backend.modules.game.simulation.component.AiComponent;
import com.berry.backend.modules.game.simulation.component.AiRank;
import com.berry.backend.modules.game.simulation.component.ContainerComponent;
import com.berry.backend.modules.game.simulation.component.ContainerState;
import com.berry.backend.modules.game.simulation.component.InventoryComponent;
import com.berry.backend.modules.game.simulation.component.WeaponHolderComponent;
import com.berry.backend.modules.game.simulation.component.WeaponState;
import com.berry.backend.modules.game.simulation.engine.RoomContext;
import com.berry.backend.modules.game.simulation.engine.RoomState;
import com.berry.backend.modules.game.simulation.event.EntityKilledEvent;
import com.berry.backend.modules.game.simulation.item.ItemInstance;
import com.berry.backend.modules.game.simulation.item.LootConfig;
import com.berry.backend.modules.game.simulation.item.LootGenerator;
import com.berry.backend.modules.game.simulation.random.RngStream;
import com.berry.backend.modules.game.simulation.world.EntityType;
import com.berry.backend.modules.game.simulation.world.SimEntity;
import com.berry.backend.modules.game.simulation.world.System;

import java.util.ArrayList;
import java.util.List;

/**
 * 尸体搜刮系统：AI / 玩家死亡后转化为可直接打开的尸体容器，
 * 预置其背包物品、武器与按 AI 等级生成的额外战利品（不进入搜索耗时流程）。
 */
public final class CorpseLootSystem implements System {

    public static final int ORDER = 75;

    public static final String CONTAINER_TYPE_CORPSE = "corpse";
    public static final String CONTAINER_CODE_PREFIX = "corpse-";

    private final LootConfig lootConfig;
    private final AffixConfig affixConfig;

    public CorpseLootSystem(LootConfig lootConfig, AffixConfig affixConfig) {
        this.lootConfig = lootConfig;
        this.affixConfig = affixConfig;
    }

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public void onAttach(RoomContext ctx) {
        ctx.events().subscribe(EntityKilledEvent.class, event -> handleKill(ctx, event));
    }

    @Override
    public void tick(RoomContext ctx, long tick, double dtSeconds) {
        // 尸体生成在击杀事件中同步处理
    }

    private void handleKill(RoomContext ctx, EntityKilledEvent event) {
        if (ctx.state() != RoomState.RUNNING || event.victim() == null) {
            return;
        }
        SimEntity victim = ctx.world().getById(event.victim().getId());
        if (victim == null) {
            return;
        }
        if (victim.getType() != EntityType.AI && victim.getType() != EntityType.PLAYER) {
            return;
        }
        if (victim.get(ContainerComponent.class) != null) {
            return;
        }

        String corpseCode = CONTAINER_CODE_PREFIX + victim.getCode();
        List<ItemInstance> items = new ArrayList<>();

        InventoryComponent inventory = victim.get(InventoryComponent.class);
        if (inventory != null) {
            items.addAll(inventory.getItems());
        }

        WeaponHolderComponent holder = victim.get(WeaponHolderComponent.class);
        if (holder != null && !holder.getSlots().isEmpty()) {
            if (victim.getType() == EntityType.PLAYER) {
                for (int i = 0; i < holder.getSlots().size(); i++) {
                    addWeaponItem(items, holder.getSlots().get(i), corpseCode + "-weapon-" + i);
                }
            } else {
                int activeSlot = Math.max(0, Math.min(holder.getActiveSlot(), holder.getSlots().size() - 1));
                addWeaponItem(items, holder.getSlots().get(activeSlot), corpseCode + "-weapon-" + activeSlot);
            }
        }

        if (victim.getType() == EntityType.AI) {
            AiComponent ai = victim.get(AiComponent.class);
            AiRank rank = ai == null || ai.getRank() == null ? AiRank.SCAV : ai.getRank();
            String lootTable = switch (rank) {
                case BOSS -> "rare";
                case RAIDER -> "military";
                case SCAV -> "common";
            };
            RngStream rng = ctx.rng().stream("corpse." + victim.getCode());
            items.addAll(LootGenerator.generateContainer(lootConfig, affixConfig,
                    lootTable, corpseCode, rng));
        }

        ContainerComponent container = new ContainerComponent();
        container.setContainerCode(corpseCode);
        container.setContainerType(CONTAINER_TYPE_CORPSE);
        container.setLootTableId("");
        container.setState(ContainerState.SEARCHED);
        container.setItems(items);
        victim.put(ContainerComponent.class, container);
    }

    private void addWeaponItem(List<ItemInstance> items, WeaponState state, String itemInstanceCode) {
        try {
            var def = lootConfig.item(state.getWeaponId());
            items.add(new ItemInstance(itemInstanceCode, def.id(), def.name(), def.category(),
                    def.weight(), def.gridWidth(), def.gridHeight(), List.of()));
        } catch (IllegalArgumentException ignored) {
            // 武器未配置物品定义时跳过
        }
    }
}
