package com.berry.backend.modules.game.simulation.system;

import com.berry.backend.modules.game.simulation.combat.CombatConfig;
import com.berry.backend.modules.game.simulation.component.ContainerComponent;
import com.berry.backend.modules.game.simulation.component.ContainerState;
import com.berry.backend.modules.game.simulation.component.HealthComponent;
import com.berry.backend.modules.game.simulation.component.InventoryComponent;
import com.berry.backend.modules.game.simulation.component.PlayerStateComponent;
import com.berry.backend.modules.game.simulation.component.StatComponent;
import com.berry.backend.modules.game.simulation.component.TransformComponent;
import com.berry.backend.modules.game.simulation.component.VelocityComponent;
import com.berry.backend.modules.game.simulation.component.WeaponHolderComponent;
import com.berry.backend.modules.game.simulation.component.WeaponState;
import com.berry.backend.modules.game.simulation.engine.PlayerSlot;
import com.berry.backend.modules.game.simulation.engine.RoomContext;
import com.berry.backend.modules.game.simulation.engine.RoomState;
import com.berry.backend.modules.game.simulation.protocol.GameMessageType;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ContainerSnapshot;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.EntitySnapshot;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.PlayerSnapshot;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidSnapshotPayload;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.WeaponSnapshot;
import com.berry.backend.modules.game.simulation.item.ItemInstance;
import com.berry.backend.modules.game.simulation.physics.PhysicsConstants;
import com.berry.backend.modules.game.simulation.world.EntityType;
import com.berry.backend.modules.game.simulation.world.SimEntity;
import com.berry.backend.modules.game.simulation.world.System;

import java.util.ArrayList;
import java.util.List;

/**
 * 快照系统：按 snapshotEveryTicks 生成并广播 20Hz raid.snapshot。
 */
public final class SnapshotSystem implements System {

    public static final int ORDER = 900;

    private final CombatConfig combatConfig;

    public SnapshotSystem(CombatConfig combatConfig) {
        this.combatConfig = combatConfig;
    }

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public void tick(RoomContext ctx, long tick, double dtSeconds) {
        if (ctx.state() != RoomState.RUNNING) {
            return;
        }
        int every = ctx.settings().snapshotEveryTicks();
        if (tick % every != 0) {
            return;
        }
        List<PlayerSnapshot> snapshots = new ArrayList<>();
        for (PlayerSlot slot : ctx.players()) {
            SimEntity entity = ctx.world().getById(slot.getEntityId());
            if (entity == null) {
                continue;
            }
            TransformComponent transform = entity.get(TransformComponent.class);
            VelocityComponent velocity = entity.get(VelocityComponent.class);
            PlayerStateComponent state = entity.get(PlayerStateComponent.class);
            HealthComponent health = entity.get(HealthComponent.class);
            if (transform == null || velocity == null || state == null) {
                continue;
            }
            InventoryComponent inventory = entity.get(InventoryComponent.class);
            List<ItemInstance> inventoryItems = inventory == null ? List.of()
                    : List.copyOf(inventory.getItems());
            StatComponent stat = entity.get(StatComponent.class);
            double walkSpeed = stat == null ? PhysicsConstants.WALK_SPEED : stat.getWalkSpeed();
            double sprintSpeed = stat == null ? PhysicsConstants.SPRINT_SPEED : stat.getSprintSpeed();
            double crouchSpeed = stat == null ? PhysicsConstants.CROUCH_SPEED : stat.getCrouchSpeed();
            double jumpSpeed = stat == null ? PhysicsConstants.JUMP_SPEED : stat.getJumpSpeed();
            WeaponHolderComponent weaponHolder = entity.get(WeaponHolderComponent.class);
            int activeWeaponSlot = weaponHolder == null ? 0 : weaponHolder.getActiveSlot();
            List<WeaponSnapshot> weapons = new ArrayList<>();
            if (weaponHolder != null) {
                for (WeaponState weaponState : weaponHolder.getSlots()) {
                    var weaponConfig = combatConfig.weapon(weaponState.getWeaponId());
                    double durability = weaponState.getDurability() < 0.0
                            ? weaponConfig.maxDurability() : weaponState.getDurability();
                    String loadedAmmoId = weaponState.getLoadedAmmoId();
                    if (loadedAmmoId == null || loadedAmmoId.isBlank()
                            || !combatConfig.isAmmoCompatible(weaponConfig.id(), loadedAmmoId)) {
                        loadedAmmoId = weaponConfig.ammoId();
                    }
                    String selectedAmmoId = weaponState.getSelectedAmmoId();
                    if (selectedAmmoId == null || selectedAmmoId.isBlank()
                            || !combatConfig.isAmmoCompatible(weaponConfig.id(), selectedAmmoId)) {
                        selectedAmmoId = loadedAmmoId;
                    }
                    int reserveAmmo = weaponState.getReserveAmmo();
                    if (inventory != null) {
                        reserveAmmo = 0;
                        for (ItemInstance invItem : inventoryItems) {
                            if (selectedAmmoId.equals(invItem.itemId())) {
                                reserveAmmo += invItem.count();
                            }
                        }
                    }
                    var loadedAmmo = combatConfig.ammo(loadedAmmoId);
                    var selectedAmmo = combatConfig.ammo(selectedAmmoId);
                    weapons.add(new WeaponSnapshot(weaponConfig.id(), weaponConfig.name(),
                            weaponState.getAmmoInMag(), reserveAmmo,
                            (int) Math.round(durability), weaponConfig.maxDurability(),
                            combatConfig.caliberForWeapon(weaponConfig.id()),
                            loadedAmmo.id(), loadedAmmo.name(),
                            selectedAmmo.id(), selectedAmmo.name()));
                }
            }
            snapshots.add(new PlayerSnapshot(
                    entity.getCode(),
                    slot.getUserCode(),
                    transform.getX(),
                    transform.getY(),
                    velocity.getVx(),
                    velocity.getVy(),
                    state.getState().wire(),
                    state.isOnGround(),
                    slot.getLastProcessedSeq(),
                    health == null ? 0 : health.getCurrent(),
                    inventoryItems,
                    activeWeaponSlot,
                    weapons,
                    walkSpeed,
                    sprintSpeed,
                    crouchSpeed,
                    jumpSpeed));
        }
        List<EntitySnapshot> aiSnapshots = new ArrayList<>();
        for (SimEntity entity : ctx.world().entities()) {
            if (entity.getType() != EntityType.AI) {
                continue;
            }
            TransformComponent transform = entity.get(TransformComponent.class);
            VelocityComponent velocity = entity.get(VelocityComponent.class);
            PlayerStateComponent state = entity.get(PlayerStateComponent.class);
            HealthComponent health = entity.get(HealthComponent.class);
            if (transform == null || velocity == null || state == null || health == null) {
                continue;
            }
            aiSnapshots.add(new EntitySnapshot(entity.getCode(), EntityType.AI.wire(),
                    transform.getX(), transform.getY(), velocity.getVx(), velocity.getVy(),
                    state.getState().wire(), state.isOnGround(), health.getCurrent()));
        }
        List<ContainerSnapshot> containerSnapshots = new ArrayList<>();
        for (SimEntity entity : ctx.world().entities()) {
            ContainerComponent container = entity.get(ContainerComponent.class);
            if (container == null) {
                continue;
            }
            TransformComponent transform = entity.get(TransformComponent.class);
            if (transform == null) {
                continue;
            }
            List<ItemInstance> items = container.getState() == ContainerState.SEARCHED
                    ? List.copyOf(container.getItems()) : List.of();
            String containerCode = container.getContainerCode() == null || container.getContainerCode().isBlank()
                    ? entity.getCode() : container.getContainerCode();
            containerSnapshots.add(new ContainerSnapshot(containerCode, container.getContainerType(),
                    transform.getX(), transform.getY(), container.getState().name().toLowerCase(),
                    container.getSearchTicksRemaining(), items));
        }
        ctx.broadcast(GameMessageType.RAID_SNAPSHOT,
                new RaidSnapshotPayload(tick, java.lang.System.currentTimeMillis(), snapshots, aiSnapshots,
                        containerSnapshots));
    }
}
