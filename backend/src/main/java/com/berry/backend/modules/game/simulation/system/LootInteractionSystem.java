package com.berry.backend.modules.game.simulation.system;

import com.berry.backend.modules.game.simulation.affix.AffixConfig;
import com.berry.backend.modules.game.simulation.command.GameCommand;
import com.berry.backend.modules.game.simulation.component.ContainerComponent;
import com.berry.backend.modules.game.simulation.component.ContainerState;
import com.berry.backend.modules.game.simulation.component.ColliderComponent;
import com.berry.backend.modules.game.simulation.component.HealthComponent;
import com.berry.backend.modules.game.simulation.component.InputComponent;
import com.berry.backend.modules.game.simulation.component.InventoryComponent;
import com.berry.backend.modules.game.simulation.component.ItemDropComponent;
import com.berry.backend.modules.game.simulation.component.StatComponent;
import com.berry.backend.modules.game.simulation.component.TransformComponent;
import com.berry.backend.modules.game.simulation.engine.PlayerSlot;
import com.berry.backend.modules.game.simulation.engine.RoomContext;
import com.berry.backend.modules.game.simulation.engine.RoomState;
import com.berry.backend.modules.game.simulation.item.InventoryManager;
import com.berry.backend.modules.game.simulation.item.ItemCategory;
import com.berry.backend.modules.game.simulation.item.ItemInstance;
import com.berry.backend.modules.game.simulation.item.LootConfig;
import com.berry.backend.modules.game.simulation.item.LootGenerator;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ContainerSearchedEvent;
import com.berry.backend.modules.game.simulation.protocol.GameDefaults;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ItemPickedUpEvent;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ItemUsedEvent;
import com.berry.backend.modules.game.simulation.protocol.InteractAction;
import com.berry.backend.modules.game.simulation.protocol.RaidEventType;
import com.berry.backend.modules.game.simulation.random.RngStream;
import com.berry.backend.modules.game.simulation.stat.PlayerStatCalculator;
import com.berry.backend.modules.game.simulation.world.EntityType;
import com.berry.backend.modules.game.simulation.world.SimEntity;
import com.berry.backend.modules.game.simulation.world.System;

import java.util.ArrayList;
import java.util.List;

/**
 * 搜刮/容器交互系统：搜索耗时、懒生成掉落、拾取校验、丢弃、狗牌等词条即时重算。
 */
public final class LootInteractionSystem implements System {

    public static final int ORDER = 70;
    private static final double MIN_LOOT_SPEED = 0.1;

    private final LootConfig lootConfig;
    private final AffixConfig affixConfig;

    public LootInteractionSystem(LootConfig lootConfig, AffixConfig affixConfig) {
        this.lootConfig = lootConfig;
        this.affixConfig = affixConfig;
    }

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public void handleCommand(RoomContext ctx, GameCommand command) {
        if (command instanceof GameCommand.UseItem useItem) {
            if (ctx.state() == RoomState.RUNNING && useItem.slot() != GameDefaults.THROWABLE_SLOT) {
                handleUseItem(ctx, useItem);
            }
            return;
        }
        if (!(command instanceof GameCommand.Interact interact)) {
            return;
        }
        if (ctx.state() != RoomState.RUNNING) {
            return;
        }
        PlayerSlot slot = ctx.findPlayer(interact.userCode());
        if (slot == null || !slot.acceptSeq(interact.seq())) {
            return;
        }
        SimEntity player = ctx.world().getById(slot.getEntityId());
        if (player == null) {
            return;
        }
        if (interact.action() == InteractAction.SEARCH) {
            handleSearch(ctx, player, interact.targetCode());
        } else if (interact.action() == InteractAction.PICKUP) {
            handlePickup(ctx, player, interact.targetCode());
        } else if (interact.action() == InteractAction.DROP) {
            handleDrop(ctx, player, interact.targetCode());
        }
    }

    @Override
    public void tick(RoomContext ctx, long tick, double dtSeconds) {
        if (ctx.state() != RoomState.RUNNING) {
            return;
        }
        for (SimEntity entity : ctx.world().entities()) {
            ContainerComponent container = entity.get(ContainerComponent.class);
            if (container == null || container.getState() != ContainerState.SEARCHING) {
                continue;
            }
            container.setSearchTicksRemaining(container.getSearchTicksRemaining() - 1);
            if (container.getSearchTicksRemaining() <= 0) {
                container.setState(ContainerState.SEARCHED);
                ctx.emitEvent(RaidEventType.CONTAINER_SEARCHED,
                        new ContainerSearchedEvent(entity.getCode(), List.copyOf(container.getItems())));
            }
        }
    }

    private void handleSearch(RoomContext ctx, SimEntity player, String targetCode) {
        SimEntity containerEntity = findContainerEntity(ctx, targetCode);
        if (containerEntity == null) {
            return;
        }
        ContainerComponent container = containerEntity.require(ContainerComponent.class);
        if (container.getState() != ContainerState.UNSEARCHED) {
            return;
        }
        RngStream rng = ctx.rng().stream("loot." + container.getContainerCode());
        List<ItemInstance> generated = LootGenerator.generateContainer(lootConfig, affixConfig,
                container.getLootTableId(), container.getContainerCode(), rng);
        container.setItems(new ArrayList<>(generated));
        container.setState(ContainerState.SEARCHING);
        double lootSpeed = 1.0;
        StatComponent stat = player.get(StatComponent.class);
        if (stat != null) {
            lootSpeed = Math.max(MIN_LOOT_SPEED, stat.getLootSpeed());
        }
        int ticks = Math.max(1, (int) Math.round(lootConfig.searchTicks() / lootSpeed));
        container.setSearchTicksRemaining(ticks);
    }

    private void handleUseItem(RoomContext ctx, GameCommand.UseItem useItem) {
        PlayerSlot slot = ctx.findPlayer(useItem.userCode());
        if (slot == null || !slot.acceptSeq(useItem.seq())) {
            return;
        }
        SimEntity player = ctx.world().getById(slot.getEntityId());
        if (player == null) {
            return;
        }
        HealthComponent health = player.get(HealthComponent.class);
        InventoryComponent inventory = player.get(InventoryComponent.class);
        if (health == null || inventory == null || health.getCurrent() <= 0
                || health.getCurrent() >= health.getMax() || useItem.targetCode() == null) {
            return;
        }
        for (int i = 0; i < inventory.getItems().size(); i++) {
            ItemInstance item = inventory.getItems().get(i);
            if (!item.itemInstanceCode().equals(useItem.targetCode())) {
                continue;
            }
            var def = lootConfig.item(item.itemId());
            if (item.category() != ItemCategory.MEDICAL || def.healAmount() <= 0) {
                return;
            }
            int before = health.getCurrent();
            int after = Math.min(health.getMax(), before + def.healAmount());
            health.setCurrent(after);
            if (item.count() > 1) {
                inventory.getItems().set(i, item.withCount(item.count() - 1));
            } else {
                inventory.getItems().remove(i);
            }
            StatComponent stat = player.get(StatComponent.class);
            if (stat != null) {
                PlayerStatCalculator.recompute(stat, inventory, affixConfig);
            }
            ctx.emitEvent(RaidEventType.ITEM_USED, new ItemUsedEvent(useItem.userCode(),
                    item.itemInstanceCode(), item.itemId(), after - before, after));
            return;
        }
    }

    private void handlePickup(RoomContext ctx, SimEntity player, String itemInstanceCode) {
        if (itemInstanceCode == null || itemInstanceCode.isBlank()) {
            return;
        }
        InventoryComponent inventory = player.get(InventoryComponent.class);
        if (inventory == null) {
            return;
        }
        for (SimEntity entity : ctx.world().entities()) {
            ContainerComponent container = entity.get(ContainerComponent.class);
            if (container == null || container.getState() != ContainerState.SEARCHED) {
                continue;
            }
            for (int i = 0; i < container.getItems().size(); i++) {
                ItemInstance item = container.getItems().get(i);
                if (!item.itemInstanceCode().equals(itemInstanceCode)) {
                    continue;
                }
                if (!InventoryManager.canAdd(inventory, item)) {
                    return;
                }
                container.getItems().remove(i);
                InventoryManager.add(inventory, item);
                StatComponent stat = player.get(StatComponent.class);
                if (stat != null) {
                    PlayerStatCalculator.recompute(stat, inventory, affixConfig);
                }
                String userCode = player.get(com.berry.backend.modules.game.simulation.component.PlayerComponent.class) == null
                        ? null : player.get(com.berry.backend.modules.game.simulation.component.PlayerComponent.class).getUserCode();
                ctx.emitEvent(RaidEventType.ITEM_PICKED_UP,
                        new ItemPickedUpEvent(userCode, entity.getCode(), item.itemInstanceCode(), item.itemId()));
                return;
            }
        }
    }

    private void handleDrop(RoomContext ctx, SimEntity player, String itemInstanceCode) {
        InventoryComponent inventory = player.get(InventoryComponent.class);
        if (inventory == null || itemInstanceCode == null) {
            return;
        }
        for (int i = 0; i < inventory.getItems().size(); i++) {
            ItemInstance item = inventory.getItems().get(i);
            if (!item.itemInstanceCode().equals(itemInstanceCode)) {
                continue;
            }
            inventory.getItems().remove(i);
            TransformComponent transform = player.get(TransformComponent.class);
            ColliderComponent collider = player.get(ColliderComponent.class);
            SimEntity drop = ctx.world().spawn(EntityType.ITEM_DROP);
            double x = transform == null ? 0 : transform.getX() + (collider == null ? 0 : collider.getWidth() / 2);
            double y = transform == null ? 0 : transform.getY();
            drop.put(TransformComponent.class, new TransformComponent(x, y));
            drop.put(ItemDropComponent.class, new ItemDropComponent(item));
            StatComponent stat = player.get(StatComponent.class);
            if (stat != null) {
                PlayerStatCalculator.recompute(stat, inventory, affixConfig);
            }
            return;
        }
    }

    private SimEntity findContainerEntity(RoomContext ctx, String targetCode) {
        if (targetCode == null) {
            return null;
        }
        SimEntity byEntityCode = ctx.world().getByCode(targetCode);
        if (byEntityCode != null && byEntityCode.get(ContainerComponent.class) != null) {
            return byEntityCode;
        }
        for (SimEntity entity : ctx.world().entities()) {
            ContainerComponent container = entity.get(ContainerComponent.class);
            if (container != null && targetCode.equals(container.getContainerCode())) {
                return entity;
            }
        }
        return null;
    }
}
