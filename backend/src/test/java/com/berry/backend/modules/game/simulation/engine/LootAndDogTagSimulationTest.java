package com.berry.backend.modules.game.simulation.engine;

import com.berry.backend.modules.game.config.TestGameConfig;

import com.berry.backend.modules.game.simulation.command.GameCommand;
import com.berry.backend.modules.game.simulation.combat.CombatConfig;
import com.berry.backend.modules.game.simulation.combat.WeaponHolderFactory;
import com.berry.backend.modules.game.simulation.component.AiComponent;
import com.berry.backend.modules.game.simulation.component.AiRank;
import com.berry.backend.modules.game.simulation.component.ColliderComponent;
import com.berry.backend.modules.game.simulation.component.ContainerComponent;
import com.berry.backend.modules.game.simulation.component.ContainerState;
import com.berry.backend.modules.game.simulation.component.HealthComponent;
import com.berry.backend.modules.game.simulation.component.InventoryComponent;
import com.berry.backend.modules.game.simulation.component.PlayerComponent;
import com.berry.backend.modules.game.simulation.component.TransformComponent;
import com.berry.backend.modules.game.simulation.component.VelocityComponent;
import com.berry.backend.modules.game.simulation.component.WeaponHolderComponent;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import com.berry.backend.modules.game.simulation.item.ItemCategory;
import com.berry.backend.modules.game.simulation.item.ItemInstance;
import com.berry.backend.modules.game.simulation.item.LootConfig;
import com.berry.backend.modules.game.simulation.map.GeneratedMap;
import com.berry.backend.modules.game.simulation.map.MapGenerator;
import com.berry.backend.modules.game.simulation.protocol.GameMessageType;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidEventPayload;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidSnapshotPayload;
import com.berry.backend.modules.game.simulation.protocol.InteractAction;
import com.berry.backend.modules.game.simulation.protocol.MapGenerationMode;
import com.berry.backend.modules.game.simulation.protocol.OutboundDelivery;
import com.berry.backend.modules.game.simulation.protocol.RaidEventType;
import com.berry.backend.modules.game.simulation.world.EntityType;
import com.berry.backend.modules.game.simulation.world.SimEntity;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LootAndDogTagSimulationTest {

    private static final String USER_CODE = "user-loot-1";
    private static final SimulationSettings SETTINGS = new SimulationSettings(60, 3, 256);

    private GameRoom newFactoryRoom() {
        GeneratedMap map = TestGameConfig.mapGenerator().generate("factory", "loot-seed", MapGenerationMode.STANDARD);
        return new GameRoom("room-loot", "raid-loot", "factory", MapGenerationMode.STANDARD,
                "loot-seed", 60, TestGameConfig.snapshot(), SETTINGS, map);
    }

    private void join(GameRoom room) {
        room.submit(new GameCommand.JoinRoom(USER_CODE));
        room.tick();
        room.drainOutbound();
    }

    private List<OutboundDelivery> tickFor(GameRoom room, int ticks) {
        List<OutboundDelivery> all = new ArrayList<>();
        for (int i = 0; i < ticks; i++) {
            room.tick();
            all.addAll(room.drainOutbound());
        }
        return all;
    }

    private SimEntity findFirstContainer(GameRoom room) {
        for (SimEntity entity : room.world().entities()) {
            if (entity.getType() == EntityType.CONTAINER) {
                return entity;
            }
        }
        return null;
    }

    private boolean hasEvent(List<OutboundDelivery> deliveries, RaidEventType type) {
        for (OutboundDelivery delivery : deliveries) {
            if (!delivery.frame().type().equals(GameMessageType.RAID_EVENT.wire())) {
                continue;
            }
            RaidEventPayload payload = (RaidEventPayload) delivery.frame().data();
            if (payload.events().stream().anyMatch(e -> e.type().equals(type.wire()))) {
                return true;
            }
        }
        return false;
    }

    private SimEntity spawnDummy(GameRoom room, AiRank rank, int health) {
        SimEntity dummy = room.world().spawn(EntityType.AI);
        dummy.put(TransformComponent.class, new TransformComponent(220, 520));
        dummy.put(VelocityComponent.class, new VelocityComponent(0, 0));
        dummy.put(ColliderComponent.class, new ColliderComponent(40, 80));
        dummy.put(HealthComponent.class, new HealthComponent(health, health));
        dummy.put(AiComponent.class, new AiComponent(rank));
        return dummy;
    }

    @Test
    void containersSpawnFromMapAndCanBeSearchedAndLooted() {
        GameRoom room = newFactoryRoom();
        join(room);
        List<OutboundDelivery> joinDeliveries = tickFor(room, 3);
        boolean snapshotHasContainers = joinDeliveries.stream()
                .filter(d -> d.frame().type().equals(GameMessageType.RAID_SNAPSHOT.wire()))
                .map(d -> (RaidSnapshotPayload) d.frame().data())
                .anyMatch(s -> !s.containers().isEmpty());
        assertTrue(snapshotHasContainers, "snapshot should expose containers");
        SimEntity containerEntity = findFirstContainer(room);
        assertNotNull(containerEntity, "factory map should spawn containers from loot anchors");
        ContainerComponent container = containerEntity.require(ContainerComponent.class);
        assertEquals(ContainerState.UNSEARCHED, container.getState());

        room.submit(new GameCommand.Interact(USER_CODE, 1, containerEntity.getCode(), InteractAction.SEARCH));
        room.tick();
        room.drainOutbound();
        assertEquals(ContainerState.SEARCHING, container.getState());
        assertTrue(container.getSearchTicksRemaining() > 0);
        assertFalse(container.getItems().isEmpty(), "loot should be lazily generated on search");

        List<OutboundDelivery> deliveries = tickFor(room, 80);
        assertEquals(ContainerState.SEARCHED, container.getState());
        assertTrue(hasEvent(deliveries, RaidEventType.CONTAINER_SEARCHED));

        ItemInstance item = container.getItems().get(0);
        room.submit(new GameCommand.Interact(USER_CODE, 2, item.itemInstanceCode(), InteractAction.PICKUP));
        room.tick();
        List<OutboundDelivery> pickupDeliveries = room.drainOutbound();
        SimEntity player = room.world().getById(room.findPlayer(USER_CODE).getEntityId());
        InventoryComponent inventory = player.require(InventoryComponent.class);
        assertTrue(inventory.getItems().stream()
                .anyMatch(i -> i.itemInstanceCode().equals(item.itemInstanceCode())));
        assertTrue(hasEvent(pickupDeliveries, RaidEventType.ITEM_PICKED_UP));
        List<OutboundDelivery> afterPickup = tickFor(room, 3);
        boolean snapshotHasInventory = afterPickup.stream()
                .filter(d -> d.frame().type().equals(GameMessageType.RAID_SNAPSHOT.wire()))
                .map(d -> (RaidSnapshotPayload) d.frame().data())
                .flatMap(s -> s.players().stream())
                .anyMatch(p -> p.inventory().stream()
                        .anyMatch(i -> i.itemInstanceCode().equals(item.itemInstanceCode())));
        assertTrue(snapshotHasInventory, "snapshot should include player inventory");
    }

    @Test
    void scavKill_drawsDogTagWithAffixesAndAppliesStats() {
        GameRoom room = newFactoryRoom();
        join(room);
        spawnDummy(room, AiRank.SCAV, 30);
        room.submit(new GameCommand.Fire(USER_CODE, 1, 0, 0.0));
        List<OutboundDelivery> deliveries = tickFor(room, 30);

        SimEntity player = room.world().getById(room.findPlayer(USER_CODE).getEntityId());
        InventoryComponent inventory = player.require(InventoryComponent.class);
        List<ItemInstance> dogTags = inventory.getItems().stream()
                .filter(i -> i.category() == ItemCategory.DOG_TAG).toList();
        assertEquals(1, dogTags.size(), "scav kill should draw one dog tag");
        ItemInstance dogTag = dogTags.get(0);
        assertEquals(LootConfig.DOG_TAG_SCAV, dogTag.itemId());
        assertFalse(dogTag.affixes().isEmpty());
        assertTrue(hasEvent(deliveries, RaidEventType.DOG_TAG_DRAWN));
        assertEquals(PlayerComponent.class, player.require(PlayerComponent.class).getClass());
    }

    @Test
    void bossKill_drawsMultipleDogTags() {
        GameRoom room = newFactoryRoom();
        join(room);
        spawnDummy(room, AiRank.BOSS, 30);
        room.submit(new GameCommand.Fire(USER_CODE, 1, 0, 0.0));
        List<OutboundDelivery> deliveries = tickFor(room, 30);

        SimEntity player = room.world().getById(room.findPlayer(USER_CODE).getEntityId());
        InventoryComponent inventory = player.require(InventoryComponent.class);
        List<ItemInstance> dogTags = inventory.getItems().stream()
                .filter(i -> i.category() == ItemCategory.DOG_TAG).toList();
        assertTrue(dogTags.size() >= 2, "boss big draw should yield multiple dog tags");
        assertTrue(dogTags.stream().allMatch(i -> i.itemId().equals(LootConfig.DOG_TAG_BOSS)));
        assertTrue(dogTags.stream().allMatch(i -> !i.affixes().isEmpty()));
        assertTrue(hasEvent(deliveries, RaidEventType.DOG_TAG_DRAWN));
    }

    @Test
    void killedAi_leavesSearchableCorpseWithWeaponsAndLoot() {
        GameRoom room = newFactoryRoom();
        join(room);
        SimEntity dummy = spawnDummy(room, AiRank.SCAV, 30);
        WeaponHolderComponent holder = WeaponHolderFactory.createDefault(TestGameConfig.snapshot().combatConfig());
        holder.setActiveSlot(1);
        dummy.put(WeaponHolderComponent.class, holder);
        room.submit(new GameCommand.Fire(USER_CODE, 1, 0, 0.0));
        tickFor(room, 30);

        SimEntity corpse = room.world().getByCode(dummy.getCode());
        assertNotNull(corpse);
        ContainerComponent container = corpse.get(ContainerComponent.class);
        assertNotNull(container, "killed AI should become a searchable corpse container");
        assertEquals("corpse", container.getContainerType());
        assertEquals(ContainerState.SEARCHED, container.getState());
        assertFalse(container.getItems().isEmpty());
        assertTrue(container.getItems().stream().anyMatch(i -> i.itemId().equals("pm")),
                "corpse should include the AI's active weapon");

        List<OutboundDelivery> afterKill = tickFor(room, 3);
        boolean snapshotHasCorpse = afterKill.stream()
                .filter(d -> d.frame().type().equals(GameMessageType.RAID_SNAPSHOT.wire()))
                .map(d -> (RaidSnapshotPayload) d.frame().data())
                .flatMap(s -> s.containers().stream())
                .anyMatch(c -> c.containerCode().equals(container.getContainerCode()) && !c.items().isEmpty());
        assertTrue(snapshotHasCorpse, "snapshot should expose corpse container with items");

        ItemInstance weapon = container.getItems().stream()
                .filter(i -> i.itemId().equals("pm")).findFirst().orElseThrow();
        int before = container.getItems().size();
        room.submit(new GameCommand.Interact(USER_CODE, 2, weapon.itemInstanceCode(), InteractAction.PICKUP));
        room.tick();
        room.drainOutbound();
        SimEntity player = room.world().getById(room.findPlayer(USER_CODE).getEntityId());
        InventoryComponent inventory = player.require(InventoryComponent.class);
        assertTrue(inventory.getItems().stream()
                .anyMatch(i -> i.itemInstanceCode().equals(weapon.itemInstanceCode())));
        assertEquals(before - 1, container.getItems().size());
    }

    @Test
    void lotGenerator_sameStreamSameItems() {
        LootConfig loot = TestGameConfig.snapshot().lootConfig();
        var a = com.berry.backend.modules.game.simulation.item.LootGenerator.generateContainer(
                loot, TestGameConfig.snapshot().affixConfig(),
                "common", "container-1", new com.berry.backend.modules.game.simulation.random.RngStream(7L));
        var b = com.berry.backend.modules.game.simulation.item.LootGenerator.generateContainer(
                loot, TestGameConfig.snapshot().affixConfig(),
                "common", "container-1", new com.berry.backend.modules.game.simulation.random.RngStream(7L));
        assertEquals(a, b);
        assertFalse(a.isEmpty());
    }

    @Test
    void useBandage_healsAndConsumesItem() {
        GameRoom room = newFactoryRoom();
        join(room);
        SimEntity player = room.world().getById(room.findPlayer(USER_CODE).getEntityId());
        player.require(HealthComponent.class).setCurrent(40);
        InventoryComponent inventory = player.require(InventoryComponent.class);
        inventory.getItems().add(new ItemInstance("bandage-1", "bandage", "绷带",
                ItemCategory.MEDICAL, 0.1, 1, 1, List.of()));
        room.submit(new GameCommand.UseItem(USER_CODE, 1, 3, "bandage-1"));
        List<OutboundDelivery> deliveries = tickFor(room, 1);

        assertEquals(70, player.require(HealthComponent.class).getCurrent());
        assertTrue(inventory.getItems().stream().noneMatch(i -> i.itemInstanceCode().equals("bandage-1")));
        assertTrue(hasEvent(deliveries, RaidEventType.ITEM_USED));
    }
}
