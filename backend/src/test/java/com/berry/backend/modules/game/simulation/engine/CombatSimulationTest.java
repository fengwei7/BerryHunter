package com.berry.backend.modules.game.simulation.engine;

import com.berry.backend.modules.game.config.TestGameConfig;

import com.berry.backend.modules.game.simulation.combat.CombatConfig;
import com.berry.backend.modules.game.simulation.combat.PlayerLoadout;
import com.berry.backend.modules.game.simulation.combat.WeaponConfig;
import com.berry.backend.modules.game.simulation.command.GameCommand;
import com.berry.backend.modules.game.simulation.component.ArmorComponent;
import com.berry.backend.modules.game.simulation.component.ColliderComponent;
import com.berry.backend.modules.game.simulation.component.HealthComponent;
import com.berry.backend.modules.game.simulation.component.InventoryComponent;
import com.berry.backend.modules.game.simulation.component.InputComponent;
import com.berry.backend.modules.game.simulation.component.TransformComponent;
import com.berry.backend.modules.game.simulation.component.VelocityComponent;
import com.berry.backend.modules.game.simulation.component.WeaponHolderComponent;
import com.berry.backend.modules.game.simulation.component.WeaponState;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import com.berry.backend.modules.game.simulation.protocol.GameMessageType;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ExplosionEvent;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.PlayerSnapshot;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.ProjectileFiredEvent;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidEventPayload;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidSnapshotPayload;
import com.berry.backend.modules.game.simulation.protocol.MapGenerationMode;
import com.berry.backend.modules.game.simulation.protocol.OutboundDelivery;
import com.berry.backend.modules.game.simulation.protocol.RaidEventType;
import com.berry.backend.modules.game.simulation.world.EntityType;
import com.berry.backend.modules.game.simulation.world.SimEntity;
import com.berry.backend.modules.game.simulation.world.TileType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CombatSimulationTest {

    private static final String USER_CODE = "user-code-combat";
    private static final SimulationSettings SETTINGS = new SimulationSettings(60, 3, 256);

    private GameRoom newRoom() {
        return new GameRoom("room-combat", "raid-combat", "test_arena",
                MapGenerationMode.STANDARD, "combat-seed", 60, TestGameConfig.snapshot(), SETTINGS);
    }

    private void join(GameRoom room) {
        room.submit(new GameCommand.JoinRoom(USER_CODE));
        room.tick();
        room.drainOutbound();
    }

    private SimEntity spawnDummy(GameRoom room, double x, double y, double w, double h, int health, ArmorComponent armor) {
        SimEntity dummy = room.world().spawn(EntityType.AI);
        dummy.put(TransformComponent.class, new TransformComponent(x, y));
        dummy.put(VelocityComponent.class, new VelocityComponent(0, 0));
        dummy.put(ColliderComponent.class, new ColliderComponent(w, h));
        dummy.put(HealthComponent.class, new HealthComponent(health, health));
        if (armor != null) {
            dummy.put(ArmorComponent.class, armor);
        }
        return dummy;
    }

    private List<OutboundDelivery> tickFor(GameRoom room, int ticks) {
        List<OutboundDelivery> all = new ArrayList<>();
        for (int i = 0; i < ticks; i++) {
            room.tick();
            all.addAll(room.drainOutbound());
        }
        return all;
    }

    @Test
    void fire_spawnsProjectileConsumesAmmoAndHitsTarget() {
        GameRoom room = newRoom();
        join(room);
        SimEntity dummy = spawnDummy(room, 220, 520, 40, 80, 100, null);
        room.submit(new GameCommand.Fire(USER_CODE, 1, 0, 0.0));
        List<OutboundDelivery> deliveries = tickFor(room, 30);

        SimEntity player = room.world().getById(room.findPlayer(USER_CODE).getEntityId());
        WeaponHolderComponent holder = player.require(WeaponHolderComponent.class);
        assertTrue(holder.getSlots().get(0).getAmmoInMag() == 29);
        int healthAfter = dummy.require(HealthComponent.class).getCurrent();
        assertTrue(healthAfter < 100, "dummy should take damage, health=" + healthAfter);
        assertTrue(deliveries.stream().anyMatch(d -> d.frame().type().equals(GameMessageType.RAID_EVENT.wire())
                && hasEvent(d, RaidEventType.PROJECTILE_FIRED)));
        assertTrue(deliveries.stream().anyMatch(d -> d.frame().type().equals(GameMessageType.RAID_EVENT.wire())
                && hasEvent(d, RaidEventType.HIT)));
    }

    @Test
    void wall_blocksProjectile() {
        GameRoom room = newRoom();
        join(room);
        room.tileMap().setTile(5, 17, TileType.SOLID);
        SimEntity dummy = spawnDummy(room, 250, 520, 40, 80, 100, null);
        room.submit(new GameCommand.Fire(USER_CODE, 1, 0, 0.0));
        List<OutboundDelivery> deliveries = tickFor(room, 30);
        assertTrue(dummy.require(HealthComponent.class).getCurrent() == 100,
                "wall should block bullet");
        assertTrue(deliveries.stream().noneMatch(d -> d.frame().type().equals(GameMessageType.RAID_EVENT.wire())
                && hasEvent(d, RaidEventType.HIT)));
    }

    @Test
    void armor_reducesDamageAndLosesDurability() {
        GameRoom unarmoredRoom = newRoom();
        join(unarmoredRoom);
        SimEntity unarmored = spawnDummy(unarmoredRoom, 220, 520, 40, 80, 100, null);
        unarmoredRoom.submit(new GameCommand.Fire(USER_CODE, 1, 0, 0.0));
        tickFor(unarmoredRoom, 30);
        int unarmoredDamage = 100 - unarmored.require(HealthComponent.class).getCurrent();

        GameRoom armoredRoom = newRoom();
        join(armoredRoom);
        SimEntity armored = spawnDummy(armoredRoom, 220, 520, 40, 80, 100,
                new ArmorComponent(3, 100, true, true));
        armoredRoom.submit(new GameCommand.Fire(USER_CODE, 1, 0, 0.0));
        tickFor(armoredRoom, 30);
        int armoredDamage = 100 - armored.require(HealthComponent.class).getCurrent();
        assertTrue(unarmoredDamage > armoredDamage, "armor should reduce damage: " + unarmoredDamage + " vs " + armoredDamage);
        assertTrue(armored.require(ArmorComponent.class).getDurability() < 100);
    }

    @Test
    void headshot_doesMoreDamageThanTorso() {
        GameRoom headRoom = newRoom();
        join(headRoom);
        SimEntity headTarget = spawnDummy(headRoom, 220, 544, 40, 48, 100, null);
        headRoom.submit(new GameCommand.Fire(USER_CODE, 1, 0, 0.0));
        tickFor(headRoom, 30);
        int headDamage = 100 - headTarget.require(HealthComponent.class).getCurrent();

        GameRoom torsoRoom = newRoom();
        join(torsoRoom);
        SimEntity torsoTarget = spawnDummy(torsoRoom, 220, 520, 40, 80, 100, null);
        torsoRoom.submit(new GameCommand.Fire(USER_CODE, 1, 0, 0.0));
        tickFor(torsoRoom, 30);
        int torsoDamage = 100 - torsoTarget.require(HealthComponent.class).getCurrent();
        assertTrue(headDamage > torsoDamage, "headshot should be higher: " + headDamage + " vs " + torsoDamage);
    }

    @Test
    void fireRateCooldown_blocksImmediateSecondShot_andReloadRefills() {
        GameRoom room = newRoom();
        join(room);
        room.submit(new GameCommand.Fire(USER_CODE, 1, 0, 0.0));
        room.tick();
        room.drainOutbound();
        // 同一 tick 冷却中，第二次开火被拒绝（但 seq 被消费）
        room.submit(new GameCommand.Fire(USER_CODE, 2, 0, 0.0));
        room.tick();
        room.drainOutbound();
        SimEntity player = room.world().getById(room.findPlayer(USER_CODE).getEntityId());
        WeaponHolderComponent holder = player.require(WeaponHolderComponent.class);
        assertTrue(holder.getSlots().get(0).getAmmoInMag() == 29,
                "second shot during cooldown should not consume ammo");
        // 冷却结束后可再次射击
        tickFor(room, 6);
        room.submit(new GameCommand.Fire(USER_CODE, 3, 0, 0.0));
        room.tick();
        room.drainOutbound();
        assertTrue(holder.getSlots().get(0).getAmmoInMag() == 28);

        room.submit(new GameCommand.Reload(USER_CODE, 4, 0));
        room.tick();
        room.drainOutbound();
        assertTrue(holder.getSlots().get(0).getReloadTicksRemaining() > 0);
        tickFor(room, TestGameConfig.snapshot().combatConfig().weapon(CombatConfig.AK74M).reloadTicks());
        assertTrue(holder.getSlots().get(0).getAmmoInMag() == 30);
        assertTrue(holder.getSlots().get(0).getReserveAmmo() == 88);
    }

    @Test
    void defaultLoadout_usesAk74mAndSnapshotReportsWeaponState() {
        GameRoom room = newRoom();
        join(room);
        SimEntity player = room.world().getById(room.findPlayer(USER_CODE).getEntityId());
        WeaponHolderComponent holder = player.require(WeaponHolderComponent.class);
        assertEquals(List.of(CombatConfig.AK74M, CombatConfig.PM),
                holder.getSlots().stream().map(s -> s.getWeaponId()).toList());
        assertEquals("AK-74M", TestGameConfig.snapshot().combatConfig().weapon(CombatConfig.AK74M).name());

        room.submit(new GameCommand.SwitchSlot(USER_CODE, 1, 1));
        List<OutboundDelivery> deliveries = tickFor(room, 4);
        assertEquals(1, holder.getActiveSlot());
        PlayerSnapshot snapshot = deliveries.stream()
                .filter(d -> d.frame().type().equals(GameMessageType.RAID_SNAPSHOT.wire()))
                .map(d -> (RaidSnapshotPayload) d.frame().data())
                .flatMap(p -> p.players().stream())
                .filter(p -> p.userCode().equals(USER_CODE))
                .reduce((first, second) -> second)
                .orElseThrow();
        assertEquals(1, snapshot.activeWeaponSlot());
        assertEquals(2, snapshot.weapons().size());
        assertEquals("AK-74M", snapshot.weapons().get(0).name());
        assertEquals(30, snapshot.weapons().get(0).ammoInMag());
        assertEquals("PM 手枪", snapshot.weapons().get(1).name());
        assertEquals(180.0, snapshot.walkSpeed(), 1e-6);
        assertEquals(300.0, snapshot.sprintSpeed(), 1e-6);
    }

    @Test
    void ak_firstShotIsAccurate_thenRecoilAndSpreadGrow() {
        GameRoom room = newRoom();
        join(room);
        room.submit(new GameCommand.Fire(USER_CODE, 1, 0, 0.0));
        List<ProjectileFiredEvent> first = projectileFiredEvents(tickFor(room, 1));
        assertEquals(1, first.size());
        assertEquals(0.0, first.get(0).angle(), 1e-9, "first AK shot should be exactly on aim");

        // 冷却结束后连续第二发：仍在连发恢复窗口内，散射与向上后坐力生效
        tickFor(room, 6);
        room.submit(new GameCommand.Fire(USER_CODE, 2, 0, 0.0));
        List<ProjectileFiredEvent> second = projectileFiredEvents(tickFor(room, 1));
        assertEquals(1, second.size());
        assertTrue(second.get(0).angle() < 0.0,
                "second shot should climb upward from recoil, angle=" + second.get(0).angle());
        assertFalse(Math.abs(second.get(0).angle()) < 1e-9);
    }

    private List<ProjectileFiredEvent> projectileFiredEvents(List<OutboundDelivery> deliveries) {
        List<ProjectileFiredEvent> events = new ArrayList<>();
        for (OutboundDelivery delivery : deliveries) {
            if (!delivery.frame().type().equals(GameMessageType.RAID_EVENT.wire())) {
                continue;
            }
            RaidEventPayload payload = (RaidEventPayload) delivery.frame().data();
            for (var entry : payload.events()) {
                if (entry.type().equals(RaidEventType.PROJECTILE_FIRED.wire())
                        && entry.data() instanceof ProjectileFiredEvent event) {
                    events.add(event);
                }
            }
        }
        return events;
    }

    @Test
    void explosion_damagesNearbyTargetAndOcclusionReducesDamage() {
        GameRoom openRoom = newRoom();
        join(openRoom);
        openRoom.submit(new GameCommand.Input(USER_CODE, 1, 0, Math.PI / 2.0, 0, 0));
        SimEntity openDummy = spawnDummy(openRoom, 150, 520, 40, 80, 200, null);
        openRoom.submit(new GameCommand.UseItem(USER_CODE, 2, 4, null));
        List<OutboundDelivery> openDeliveries = tickFor(openRoom, 45);
        int openDamage = 200 - openDummy.require(HealthComponent.class).getCurrent();
        assertTrue(openDamage > 0, "open explosion should damage target");
        assertTrue(openDeliveries.stream().anyMatch(d -> d.frame().type().equals(GameMessageType.RAID_EVENT.wire())
                && hasEvent(d, RaidEventType.EXPLOSION)));

        GameRoom blockedRoom = newRoom();
        join(blockedRoom);
        blockedRoom.tileMap().setTile(4, 16, TileType.SOLID);
        blockedRoom.tileMap().setTile(4, 17, TileType.SOLID);
        blockedRoom.submit(new GameCommand.Input(USER_CODE, 1, 0, Math.PI / 2.0, 0, 0));
        SimEntity blockedDummy = spawnDummy(blockedRoom, 150, 520, 40, 80, 200, null);
        blockedRoom.submit(new GameCommand.UseItem(USER_CODE, 2, 4, null));
        tickFor(blockedRoom, 45);
        int blockedDamage = 200 - blockedDummy.require(HealthComponent.class).getCurrent();
        assertTrue(blockedDamage < openDamage,
                "wall should reduce explosion damage: open=" + openDamage + " blocked=" + blockedDamage);
    }

    private boolean hasEvent(OutboundDelivery delivery, RaidEventType type) {
        RaidEventPayload payload = (RaidEventPayload) delivery.frame().data();
        return payload.events().stream().anyMatch(e -> e.type().equals(type.wire()));
    }

    @Test
    void weaponModsApplyConfiguredStatDeltas() {
        CombatConfig config = TestGameConfig.snapshot().combatConfig();
        WeaponConfig base = config.weapon(CombatConfig.AK74M);
        WeaponConfig modded = config.effectiveWeapon(CombatConfig.AK74M,
                List.of("ak_muzzle_brake", "ak_extended_mag"));
        assertEquals(40, modded.magazineSize());
        assertEquals(base.reloadTicks() + 15, modded.reloadTicks());
        assertEquals(base.recoilPerShotDegrees() - 0.12, modded.recoilPerShotDegrees(), 1e-9);
        assertEquals(base.maxRecoilDegrees() - 0.8, modded.maxRecoilDegrees(), 1e-9);

        // 50% 耐久时 wornPenalty=0.5 -> 散布/后坐力放大约 1.25 倍
        WeaponConfig worn = config.effectiveWeapon(CombatConfig.AK74M, List.of(), 50.0);
        assertEquals(base.spreadPerShotDegrees() * 1.25, worn.spreadPerShotDegrees(), 1e-9);
        assertEquals(base.recoilPerShotDegrees() * 1.25, worn.recoilPerShotDegrees(), 1e-9);
        WeaponConfig brokenStats = config.effectiveWeapon(CombatConfig.M4A1,
                List.of("m4_extended_mag"), 100.0);
        assertEquals(40, brokenStats.magazineSize());
    }

    @Test
    void deploymentArmorAndAmmoInventoryAreAppliedAndReloadConsumesAmmo() {
        GameRoom room = newRoom();
        PlayerLoadout loadout = new PlayerLoadout(
                List.of(new PlayerLoadout.DeployedWeapon(CombatConfig.AK74M, "test-w1")),
                new PlayerLoadout.DeployedArmor("armor_vest", "test-a1", 50.0),
                List.of(new PlayerLoadout.DeployedAmmo(CombatConfig.AMMO_545, "test-am1", 30)));
        room.submit(new GameCommand.JoinRoom(USER_CODE, loadout));
        room.tick();
        room.drainOutbound();
        SimEntity player = room.world().getById(room.findPlayer(USER_CODE).getEntityId());
        ArmorComponent armor = player.require(ArmorComponent.class);
        assertEquals(3, armor.getRating());
        assertEquals(50, armor.getDurability());
        assertTrue(armor.isTorsoProtection());
        assertFalse(armor.isHeadProtection());
        InventoryComponent inventory = player.require(InventoryComponent.class);
        assertEquals(30, inventory.getItems().stream()
                .filter(i -> i.itemId().equals(CombatConfig.AMMO_545))
                .mapToInt(i -> i.count()).sum());

        WeaponHolderComponent holder = player.require(WeaponHolderComponent.class);
        room.submit(new GameCommand.Fire(USER_CODE, 1, 0, 0.0));
        tickFor(room, 1);
        assertEquals(29, holder.getSlots().get(0).getAmmoInMag());
        room.submit(new GameCommand.Reload(USER_CODE, 2, 0));
        tickFor(room, 100);
        assertEquals(30, holder.getSlots().get(0).getAmmoInMag());
        assertEquals(29, inventory.getItems().stream()
                .filter(i -> i.itemId().equals(CombatConfig.AMMO_545))
                .mapToInt(i -> i.count()).sum());
        assertTrue(holder.getSlots().get(0).getDurability() < 100.0);
    }

    @Test
    void multiAmmoTypes_canSelectCompatibleAmmoAndReloadConsumesIt() {
        CombatConfig combat = TestGameConfig.snapshot().combatConfig();
        assertTrue(combat.compatibleAmmo(CombatConfig.AK74M).size() >= 3);
        assertTrue(combat.ammo("ammo_545_bp").penetration() > combat.ammo("ammo_545").penetration());
        assertTrue(combat.ammo("ammo_545").damageMultiplier() > combat.ammo("ammo_545_bp").damageMultiplier());
        assertFalse(combat.isAmmoCompatible(CombatConfig.AK74M, "ammo_918"));

        GameRoom room = newRoom();
        PlayerLoadout loadout = new PlayerLoadout(
                List.of(new PlayerLoadout.DeployedWeapon(CombatConfig.AK74M, "test-w")),
                null,
                List.of(new PlayerLoadout.DeployedAmmo(CombatConfig.AMMO_545, "am-ps", 30),
                        new PlayerLoadout.DeployedAmmo("ammo_545_bp", "am-bp", 60)));
        room.submit(new GameCommand.JoinRoom(USER_CODE, loadout));
        room.tick();
        room.drainOutbound();
        SimEntity player = room.world().getById(room.findPlayer(USER_CODE).getEntityId());
        WeaponHolderComponent holder = player.require(WeaponHolderComponent.class);
        WeaponState state = holder.getSlots().get(0);
        assertEquals("ammo_545", state.getLoadedAmmoId());

        room.submit(new GameCommand.Fire(USER_CODE, 1, 0, 0.0));
        tickFor(room, 1);
        assertEquals(29, state.getAmmoInMag());

        room.submit(new GameCommand.SelectAmmo(USER_CODE, 2, 0, "ammo_545_bp"));
        tickFor(room, 1);
        assertEquals("ammo_545_bp", state.getSelectedAmmoId());
        room.submit(new GameCommand.Reload(USER_CODE, 3, 0));
        tickFor(room, 100);
        assertEquals("ammo_545_bp", state.getLoadedAmmoId());
        assertEquals(30, state.getAmmoInMag());
        InventoryComponent inventory = player.require(InventoryComponent.class);
        assertEquals(30, inventory.getItems().stream()
                .filter(i -> i.itemId().equals("ammo_545_bp"))
                .mapToInt(i -> i.count()).sum());

        // 不兼容口径选择应被忽略
        room.submit(new GameCommand.SelectAmmo(USER_CODE, 4, 0, "ammo_918"));
        tickFor(room, 1);
        assertEquals("ammo_545_bp", state.getSelectedAmmoId());

        List<OutboundDelivery> snapshots = tickFor(room, 3);
        PlayerSnapshot snapshot = snapshots.stream()
                .filter(d -> d.frame().type().equals(GameMessageType.RAID_SNAPSHOT.wire()))
                .map(d -> (RaidSnapshotPayload) d.frame().data())
                .flatMap(s -> s.players().stream())
                .filter(p -> p.userCode().equals(USER_CODE))
                .reduce((a, b) -> b)
                .orElseThrow();
        assertEquals("5.45 BP", snapshot.weapons().get(0).loadedAmmoName());
        assertEquals("5.45 BP", snapshot.weapons().get(0).selectedAmmoName());
        assertEquals(30, snapshot.weapons().get(0).reserveAmmo());
    }
}
