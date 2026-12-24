package com.berry.backend.modules.game.simulation.command;

import com.berry.backend.modules.game.simulation.combat.PlayerLoadout;
import com.berry.backend.modules.game.simulation.protocol.InteractAction;

/**
 * 客户端意图命令（进入房间后由 tick 线程按顺序消费）。
 */
public sealed interface GameCommand permits
        GameCommand.JoinRoom,
        GameCommand.JoinLobby,
        GameCommand.StartRaid,
        GameCommand.LeaveRoom,
        GameCommand.ReadyRoom,
        GameCommand.Reconnect,
        GameCommand.Input,
        GameCommand.Fire,
        GameCommand.Reload,
        GameCommand.Interact,
        GameCommand.UseItem,
        GameCommand.SwitchSlot,
        GameCommand.SelectAmmo,
        GameCommand.Extract,
        GameCommand.Ack {

    record JoinRoom(String userCode, PlayerLoadout loadout) implements GameCommand {
        public JoinRoom(String userCode) {
            this(userCode, PlayerLoadout.defaultTest());
        }
    }

    record JoinLobby(String userCode, PlayerLoadout loadout) implements GameCommand {
        public JoinLobby(String userCode) {
            this(userCode, PlayerLoadout.defaultTest());
        }
    }

    record StartRaid(String userCode) implements GameCommand {
    }

    record LeaveRoom(String userCode) implements GameCommand {
    }

    record ReadyRoom(String userCode, boolean ready) implements GameCommand {
    }

    /** 断线重连：沿用原房间/原实体，向该玩家重新下发房间状态与战局初始化 */
    record Reconnect(String userCode) implements GameCommand {
    }

    record Input(String userCode, long seq, int keys, double mouseAngle, int mouseButtons, int clientTick)
            implements GameCommand {
    }

    record Fire(String userCode, long seq, int weaponSlot, double aimAngle) implements GameCommand {
    }

    record Reload(String userCode, long seq, int weaponSlot) implements GameCommand {
    }

    record Interact(String userCode, long seq, String targetCode, InteractAction action) implements GameCommand {
    }

    record UseItem(String userCode, long seq, int slot, String targetCode) implements GameCommand {
    }

    record SwitchSlot(String userCode, long seq, int slot) implements GameCommand {
    }

    record SelectAmmo(String userCode, long seq, int weaponSlot, String ammoId) implements GameCommand {
    }

    record Extract(String userCode, long seq, String extractPointCode) implements GameCommand {
    }

    record Ack(String userCode, long lastEventCode) implements GameCommand {
    }
}
