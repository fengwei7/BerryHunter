package com.berry.backend.modules.game.simulation.system;

import com.berry.backend.modules.game.simulation.combat.AmmoConfig;
import com.berry.backend.modules.game.simulation.combat.CombatConfig;
import com.berry.backend.modules.game.simulation.combat.WeaponConfig;
import com.berry.backend.modules.game.simulation.command.GameCommand;
import com.berry.backend.modules.game.simulation.component.ColliderComponent;
import com.berry.backend.modules.game.simulation.component.InputComponent;
import com.berry.backend.modules.game.simulation.component.InventoryComponent;
import com.berry.backend.modules.game.simulation.component.ProjectileComponent;
import com.berry.backend.modules.game.simulation.component.StatComponent;
import com.berry.backend.modules.game.simulation.component.TransformComponent;
import com.berry.backend.modules.game.simulation.component.VelocityComponent;
import com.berry.backend.modules.game.simulation.component.WeaponHolderComponent;
import com.berry.backend.modules.game.simulation.component.WeaponState;
import com.berry.backend.modules.game.simulation.engine.PlayerSlot;
import com.berry.backend.modules.game.simulation.engine.RoomContext;
import com.berry.backend.modules.game.simulation.engine.RoomState;
import com.berry.backend.modules.game.simulation.event.NoiseEvent;
import com.berry.backend.modules.game.simulation.physics.PhysicsConstants;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ProjectileFiredEvent;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ReloadEvent;
import com.berry.backend.modules.game.simulation.protocol.RaidEventType;
import com.berry.backend.modules.game.simulation.random.RngStream;
import com.berry.backend.modules.game.simulation.world.EntityType;
import com.berry.backend.modules.game.simulation.world.SimEntity;
import com.berry.backend.modules.game.simulation.item.ItemInstance;
import com.berry.backend.modules.game.simulation.world.System;

import java.util.List;

/**
 * 武器系统：开火速率/弹匣/换弹/切枪/后坐力散布，服务端权威生成投射物。
 */
public final class WeaponSystem implements System {

    public static final int ORDER = 40;

    private final CombatConfig config;

    public WeaponSystem(CombatConfig config) {
        this.config = config;
    }

    @Override
    public int order() {
        return ORDER;
    }

    @Override
    public void handleCommand(RoomContext ctx, GameCommand command) {
        if (ctx.state() != RoomState.RUNNING) {
            return;
        }
        if (command instanceof GameCommand.Fire fire) {
            handleFire(ctx, fire);
        } else if (command instanceof GameCommand.Reload reload) {
            handleReload(ctx, reload);
        } else if (command instanceof GameCommand.SwitchSlot switchSlot) {
            handleSwitchSlot(ctx, switchSlot);
        } else if (command instanceof GameCommand.SelectAmmo selectAmmo) {
            handleSelectAmmo(ctx, selectAmmo);
        }
    }

    @Override
    public void tick(RoomContext ctx, long tick, double dtSeconds) {
        for (SimEntity entity : ctx.world().entities()) {
            WeaponHolderComponent holder = entity.get(WeaponHolderComponent.class);
            if (holder == null) {
                continue;
            }
            for (WeaponState state : holder.getSlots()) {
                WeaponConfig weapon = config.effectiveWeapon(state.getWeaponId(), state.getMods(), state.getDurability());
                if (state.getFireCooldownTicks() > 0) {
                    state.setFireCooldownTicks(state.getFireCooldownTicks() - 1);
                }
                if (state.getReloadTicksRemaining() > 0) {
                    state.setReloadTicksRemaining(state.getReloadTicksRemaining() - 1);
                    if (state.getReloadTicksRemaining() == 0) {
                        finishReload(entity, state);
                    }
                }
                if (state.getTicksSinceLastShot() < Integer.MAX_VALUE) {
                    state.setTicksSinceLastShot(state.getTicksSinceLastShot() + 1);
                }
                if (state.getConsecutiveShots() > 0
                        && state.getTicksSinceLastShot() >= Math.max(1, weapon.recoilRecoveryTicks())) {
                    state.setConsecutiveShots(0);
                }
            }
        }
    }

    private void handleFire(RoomContext ctx, GameCommand.Fire fire) {
        PlayerSlot slot = ctx.findPlayer(fire.userCode());
        if (slot == null || !slot.acceptSeq(fire.seq())) {
            return;
        }
        SimEntity entity = ctx.world().getById(slot.getEntityId());
        if (entity == null) {
            return;
        }
        WeaponHolderComponent holder = entity.get(WeaponHolderComponent.class);
        if (holder == null || holder.getSlots().isEmpty()) {
            return;
        }
        int slotIndex = fire.weaponSlot();
        if (slotIndex < 0 || slotIndex >= holder.getSlots().size()) {
            slotIndex = holder.getActiveSlot();
        }
        fireEntity(ctx, entity, slotIndex, fire.aimAngle());
    }

    /**
     * 实体开火（玩家/AI 共用，不处理客户端 seq；seq 由外部入口校验）。
     */
    public void fireEntity(RoomContext ctx, SimEntity entity, int slotIndex, double aimAngle) {
        if (entity == null) {
            return;
        }
        WeaponHolderComponent holder = entity.get(WeaponHolderComponent.class);
        if (holder == null || holder.getSlots().isEmpty()) {
            return;
        }
        if (slotIndex < 0 || slotIndex >= holder.getSlots().size()) {
            slotIndex = holder.getActiveSlot();
        }
        if (slotIndex < 0 || slotIndex >= holder.getSlots().size()) {
            return;
        }
        WeaponState state = holder.getSlots().get(slotIndex);
        WeaponConfig weapon = config.effectiveWeapon(state.getWeaponId(), state.getMods(), state.getDurability());
        String loadedAmmoId = state.getLoadedAmmoId();
        if (loadedAmmoId == null || !config.isAmmoCompatible(weapon.id(), loadedAmmoId)) {
            loadedAmmoId = weapon.ammoId();
        }
        AmmoConfig ammo = config.ammo(loadedAmmoId);
        double durability = state.getDurability() < 0.0 ? weapon.maxDurability() : state.getDurability();
        if (state.getReloadTicksRemaining() > 0 || state.getFireCooldownTicks() > 0
                || state.getAmmoInMag() <= 0 || durability <= 0.0) {
            return;
        }
        int burstShotIndex = state.getConsecutiveShots();
        state.setDurability(Math.max(0.0, durability - weapon.durabilityLossPerShot()));
        state.setAmmoInMag(state.getAmmoInMag() - 1);
        state.setFireCooldownTicks(fireIntervalTicks(weapon, ctx.settings().tickRate()));
        state.setConsecutiveShots(burstShotIndex + 1);
        state.setTicksSinceLastShot(0);
        state.setShotsFired(state.getShotsFired() + 1);

        // 首发散射使用 spreadDegrees（AK 为 0 -> 首发必定精准），之后按连发数叠加随机散射与向上后坐力
        double spread = Math.min(weapon.maxSpreadDegrees(),
                weapon.spreadDegrees() + burstShotIndex * weapon.spreadPerShotDegrees())
                * Math.max(0.1, ammo.spreadModifier());
        double recoilClimb = Math.min(weapon.maxRecoilDegrees(),
                burstShotIndex * weapon.recoilPerShotDegrees()) * Math.max(0.1, ammo.recoilModifier());
        RngStream rng = ctx.rng().stream("combat." + entity.getCode() + ".shot." + state.getShotsFired());
        double spreadOffset = (rng.nextDouble() * 2.0 - 1.0) * Math.toRadians(spread);
        double facing = Math.cos(aimAngle) >= 0.0 ? 1.0 : -1.0;
        double recoilOffset = -facing * Math.toRadians(recoilClimb);
        double angle = aimAngle + spreadOffset + recoilOffset;

        TransformComponent transform = entity.require(TransformComponent.class);
        ColliderComponent collider = entity.require(ColliderComponent.class);
        double muzzleX = transform.getX() + collider.getWidth() * 0.5;
        double muzzleY = transform.getY() + collider.getHeight() * 0.5;
        StatComponent stats = entity.get(StatComponent.class);
        double damageMultiplier = stats == null ? 1.0 : stats.getDamageMultiplier();
        spawnProjectile(ctx, entity.getCode(), entity.getId(), weapon, ammo, muzzleX, muzzleY, angle,
                damageMultiplier);
        ctx.emitEvent(RaidEventType.PROJECTILE_FIRED,
                new ProjectileFiredEvent(entity.getCode(), weapon.id(), muzzleX, muzzleY, angle));
        double noiseRadius = Math.max(weapon.spreadDegrees() * 100.0, 500.0)
                * Math.max(0.1, ammo.noiseMultiplier());
        ctx.events().publish(new NoiseEvent(muzzleX, muzzleY, noiseRadius, entity.getCode()));
    }

    private void handleReload(RoomContext ctx, GameCommand.Reload reload) {
        PlayerSlot slot = ctx.findPlayer(reload.userCode());
        if (slot == null || !slot.acceptSeq(reload.seq())) {
            return;
        }
        SimEntity entity = ctx.world().getById(slot.getEntityId());
        if (entity == null) {
            return;
        }
        WeaponHolderComponent holder = entity.get(WeaponHolderComponent.class);
        if (holder == null || holder.getSlots().isEmpty()) {
            return;
        }
        int slotIndex = reload.weaponSlot();
        if (slotIndex < 0 || slotIndex >= holder.getSlots().size()) {
            slotIndex = holder.getActiveSlot();
        }
        WeaponState state = holder.getSlots().get(slotIndex);
        WeaponConfig weapon = config.effectiveWeapon(state.getWeaponId(), state.getMods(), state.getDurability());
        String targetAmmo = resolveSelectedAmmo(state, weapon);
        InventoryComponent inventory = entity.get(InventoryComponent.class);
        boolean hasReserveAmmo = inventory == null
                ? state.getReserveAmmo() > 0
                : totalAmmo(inventory, targetAmmo) > 0;
        boolean sameLoaded = targetAmmo.equals(resolveLoadedAmmo(state, weapon));
        if (state.getReloadTicksRemaining() > 0
                || (sameLoaded && state.getAmmoInMag() >= weapon.magazineSize())
                || !hasReserveAmmo) {
            return;
        }
        state.setReloadAmmoId(targetAmmo);
        state.setReloadTicksRemaining(weapon.reloadTicks());
        ctx.emitEvent(RaidEventType.RELOAD,
                new ReloadEvent(entity.getCode(), weapon.id(), weapon.reloadTicks()));
    }

    private void handleSwitchSlot(RoomContext ctx, GameCommand.SwitchSlot switchSlot) {
        PlayerSlot slot = ctx.findPlayer(switchSlot.userCode());
        if (slot == null || !slot.acceptSeq(switchSlot.seq())) {
            return;
        }
        SimEntity entity = ctx.world().getById(slot.getEntityId());
        if (entity == null) {
            return;
        }
        WeaponHolderComponent holder = entity.get(WeaponHolderComponent.class);
        if (holder == null) {
            return;
        }
        int target = switchSlot.slot();
        if (target < 0 || target >= holder.getSlots().size()) {
            return;
        }
        WeaponState current = holder.getSlots().get(holder.getActiveSlot());
        if (current.getReloadTicksRemaining() > 0) {
            return;
        }
        holder.setActiveSlot(target);
    }

    private void handleSelectAmmo(RoomContext ctx, GameCommand.SelectAmmo selectAmmo) {
        PlayerSlot slot = ctx.findPlayer(selectAmmo.userCode());
        if (slot == null || !slot.acceptSeq(selectAmmo.seq())) {
            return;
        }
        SimEntity entity = ctx.world().getById(slot.getEntityId());
        if (entity == null) {
            return;
        }
        WeaponHolderComponent holder = entity.get(WeaponHolderComponent.class);
        if (holder == null || holder.getSlots().isEmpty()) {
            return;
        }
        int slotIndex = selectAmmo.weaponSlot();
        if (slotIndex < 0 || slotIndex >= holder.getSlots().size()) {
            slotIndex = holder.getActiveSlot();
        }
        if (slotIndex < 0 || slotIndex >= holder.getSlots().size()) {
            return;
        }
        WeaponState state = holder.getSlots().get(slotIndex);
        if (state.getReloadTicksRemaining() > 0
                || !config.isAmmoCompatible(state.getWeaponId(), selectAmmo.ammoId())) {
            return;
        }
        InventoryComponent inventory = entity.get(InventoryComponent.class);
        if (inventory != null && totalAmmo(inventory, selectAmmo.ammoId()) <= 0) {
            return;
        }
        state.setSelectedAmmoId(selectAmmo.ammoId());
    }

    private String resolveLoadedAmmo(WeaponState state, WeaponConfig weapon) {
        String loaded = state.getLoadedAmmoId();
        if (loaded == null || loaded.isBlank() || !config.isAmmoCompatible(weapon.id(), loaded)) {
            return weapon.ammoId();
        }
        return loaded;
    }

    private String resolveSelectedAmmo(WeaponState state, WeaponConfig weapon) {
        String selected = state.getSelectedAmmoId();
        if (selected == null || selected.isBlank() || !config.isAmmoCompatible(weapon.id(), selected)) {
            return weapon.ammoId();
        }
        return selected;
    }

    private void finishReload(SimEntity entity, WeaponState state) {
        WeaponConfig weapon = config.effectiveWeapon(state.getWeaponId(), state.getMods(), state.getDurability());
        String targetAmmo = state.getReloadAmmoId();
        if (targetAmmo == null || targetAmmo.isBlank()
                || !config.isAmmoCompatible(weapon.id(), targetAmmo)) {
            targetAmmo = resolveSelectedAmmo(state, weapon);
        }
        String loadedAmmo = resolveLoadedAmmo(state, weapon);
        InventoryComponent inventory = entity.get(InventoryComponent.class);
        if (inventory == null) {
            int needed = weapon.magazineSize() - state.getAmmoInMag();
            int moved = Math.min(needed, state.getReserveAmmo());
            state.setAmmoInMag(state.getAmmoInMag() + moved);
            state.setReserveAmmo(state.getReserveAmmo() - moved);
            state.setLoadedAmmoId(targetAmmo);
        } else {
            if (!targetAmmo.equals(loadedAmmo)) {
                // 换用不同弹种：替换弹匣（旧弹匣剩余子弹不回收）
                state.setAmmoInMag(0);
            }
            int needed = weapon.magazineSize() - state.getAmmoInMag();
            int moved = consumeAmmo(inventory, targetAmmo, needed);
            state.setAmmoInMag(state.getAmmoInMag() + moved);
            state.setLoadedAmmoId(targetAmmo);
            state.setReserveAmmo(totalAmmo(inventory, targetAmmo));
        }
        state.setReloadAmmoId(null);
        state.setConsecutiveShots(0);
    }

    private int totalAmmo(InventoryComponent inventory, String ammoId) {
        int total = 0;
        for (ItemInstance item : inventory.getItems()) {
            if (ammoId.equals(item.itemId())) {
                total += item.count();
            }
        }
        return total;
    }

    private int consumeAmmo(InventoryComponent inventory, String ammoId, int needed) {
        int remaining = needed;
        List<ItemInstance> items = inventory.getItems();
        for (int i = items.size() - 1; i >= 0 && remaining > 0; i--) {
            ItemInstance item = items.get(i);
            if (!ammoId.equals(item.itemId())) {
                continue;
            }
            int take = Math.min(remaining, item.count());
            remaining -= take;
            int left = item.count() - take;
            if (left <= 0) {
                items.remove(i);
            } else {
                items.set(i, item.withCount(left));
            }
        }
        return needed - remaining;
    }

    private int fireIntervalTicks(WeaponConfig weapon, int tickRate) {
        double ticks = 60.0 * tickRate / weapon.fireRateRpm();
        return Math.max(1, (int) Math.ceil(ticks));
    }

    private void spawnProjectile(RoomContext ctx, String ownerCode, long ownerId, WeaponConfig weapon,
                                 AmmoConfig ammo, double x, double y, double angle, double damageMultiplier) {
        SimEntity projectile = ctx.world().spawn(EntityType.PROJECTILE);
        projectile.put(TransformComponent.class, new TransformComponent(x, y));
        projectile.put(VelocityComponent.class, new VelocityComponent(
                Math.cos(angle) * ammo.velocity(), Math.sin(angle) * ammo.velocity()));
        ProjectileComponent component = new ProjectileComponent();
        component.setOwnerEntityId(ownerId);
        component.setOwnerEntityCode(ownerCode);
        component.setWeaponId(weapon.id());
        component.setAmmoId(ammo.id());
        component.setArmorDamageMultiplier(ammo.armorDamageMultiplier());
        component.setFragmentationChance(ammo.fragmentationChance());
        component.setFragmentationDamageMultiplier(ammo.fragmentationDamageMultiplier());
        component.setDamage(weapon.damage() * ammo.damageMultiplier() * damageMultiplier);
        component.setPenetrationRemaining(ammo.penetration());
        component.setDamageDecayPerPenetration(ammo.damageDecayPerPenetration());
        component.setFalloffStart(ammo.falloffStart());
        component.setFalloffPerUnit(ammo.falloffPerUnit());
        component.setGravity(ammo.gravity());
        component.setMaxAgeTicks(Math.max(1,
                (int) Math.ceil(ammo.maxRange() / Math.max(1.0, ammo.velocity()) * ctx.settings().tickRate())));
        projectile.put(ProjectileComponent.class, component);
    }
}
