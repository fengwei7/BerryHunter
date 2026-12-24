package com.berry.backend.modules.game.simulation.engine;

import com.berry.backend.modules.game.config.TestGameConfig;

import com.berry.backend.modules.game.simulation.ai.AiConfig;
import com.berry.backend.modules.game.simulation.ai.AiEntityFactory;
import com.berry.backend.modules.game.simulation.combat.CombatConfig;
import com.berry.backend.modules.game.simulation.command.GameCommand;
import com.berry.backend.modules.game.simulation.component.AiComponent;
import com.berry.backend.modules.game.simulation.component.AiRank;
import com.berry.backend.modules.game.simulation.component.AiState;
import com.berry.backend.modules.game.simulation.component.HealthComponent;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;
import com.berry.backend.modules.game.simulation.protocol.GameMessageType;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.EntitySnapshot;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidSnapshotPayload;
import com.berry.backend.modules.game.simulation.protocol.MapGenerationMode;
import com.berry.backend.modules.game.simulation.protocol.OutboundDelivery;
import com.berry.backend.modules.game.simulation.protocol.RaidEventType;
import com.berry.backend.modules.game.simulation.protocol.GamePayloads.RaidEventPayload;
import com.berry.backend.modules.game.simulation.world.SimEntity;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiSimulationTest {

    private static final String USER_CODE = "user-ai-1";
    private static final SimulationSettings SETTINGS = new SimulationSettings(60, 3, 256);

    private GameRoom newArenaRoom() {
        return new GameRoom("room-ai", "raid-ai", "test_arena",
                MapGenerationMode.STANDARD, "ai-seed", 60, TestGameConfig.snapshot(), SETTINGS);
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
    void aiSpotsPlayerAndFiresUnifiedWeapon() {
        GameRoom room = newArenaRoom();
        room.submit(new GameCommand.JoinRoom(USER_CODE));
        room.tick();
        room.drainOutbound();

        AiConfig aiConfig = TestGameConfig.snapshot().aiConfig();
        CombatConfig combatConfig = TestGameConfig.snapshot().combatConfig();
        SimEntity ai = AiEntityFactory.spawn(room.world(), AiRank.SCAV, 250, 528, aiConfig, combatConfig);
        AiComponent aiComponent = ai.require(AiComponent.class);
        assertEquals(AiState.IDLE, aiComponent.getState());

        List<OutboundDelivery> deliveries = tickFor(room, 120);
        assertEquals(AiState.COMBAT, aiComponent.getState());
        assertNotNull(aiComponent.getTargetEntityId());
        assertTrue(deliveries.stream().anyMatch(d -> d.frame().type().equals(GameMessageType.RAID_EVENT.wire())
                && hasEvent(d, RaidEventType.PROJECTILE_FIRED)));

        SimEntity player = room.world().getById(room.findPlayer(USER_CODE).getEntityId());
        int health = player.require(HealthComponent.class).getCurrent();
        assertTrue(health < 100, "AI should damage player via unified projectile system, health=" + health);

        boolean hasAiSnapshot = deliveries.stream()
                .filter(d -> d.frame().type().equals(GameMessageType.RAID_SNAPSHOT.wire()))
                .map(d -> (RaidSnapshotPayload) d.frame().data())
                .anyMatch(p -> p.ai().stream().map(EntitySnapshot::entityCode).anyMatch(c -> c.equals(ai.getCode())));
        assertTrue(hasAiSnapshot, "snapshot should include AI entities");
    }

    @Test
    void aiHearsPlayerGunshotWhenOutsideVision() {
        GameRoom room = newArenaRoom();
        room.submit(new GameCommand.JoinRoom(USER_CODE));
        room.tick();
        room.drainOutbound();

        SimEntity ai = AiEntityFactory.spawn(room.world(), AiRank.SCAV, 550, 528,
                TestGameConfig.snapshot().aiConfig(), TestGameConfig.snapshot().combatConfig());
        AiComponent aiComponent = ai.require(AiComponent.class);
        room.tick();
        room.drainOutbound();
        assertEquals(AiState.IDLE, aiComponent.getState());

        room.submit(new GameCommand.Fire(USER_CODE, 1, 0, 0.0));
        room.tick();
        room.drainOutbound();
        assertEquals(AiState.ALERTED, aiComponent.getState());
    }

    @Test
    void playerDeathEndsRaidWithDiedStatus() {
        GameRoom room = newArenaRoom();
        room.submit(new GameCommand.JoinRoom(USER_CODE));
        room.tick();
        room.drainOutbound();

        SimEntity player = room.world().getById(room.findPlayer(USER_CODE).getEntityId());
        player.require(HealthComponent.class).setCurrent(0);
        room.tick();
        List<OutboundDelivery> deliveries = room.drainOutbound();
        assertEquals(RoomState.ENDED, room.getState());
        assertTrue(deliveries.stream().anyMatch(d -> d.frame().type().equals(GameMessageType.RAID_END.wire())));
        assertEquals("died", room.lastRoomEndedEvent().result().status());
    }

    private boolean hasEvent(OutboundDelivery delivery, RaidEventType type) {
        if (!(delivery.frame().data() instanceof RaidEventPayload payload)) {
            return false;
        }
        return payload.events().stream().anyMatch(e -> e.type().equals(type.wire()));
    }
}
