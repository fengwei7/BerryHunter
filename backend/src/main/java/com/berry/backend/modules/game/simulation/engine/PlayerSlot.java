package com.berry.backend.modules.game.simulation.engine;

import com.berry.backend.modules.game.simulation.combat.PlayerLoadout;

import java.util.ArrayList;
import java.util.List;

/**
 * 房间内玩家槽位（userCode -> 实体/seq/准备状态）。
 */
public final class PlayerSlot {

    private final String userCode;
    private long entityId;
    private String entityCode;
    private long lastProcessedSeq;
    private boolean ready;
    private boolean connected = true;
    private boolean dead;
    private boolean settled;
    private List<String> deployedWeaponCodes = new ArrayList<>();
    private String armorId;
    private String armorItemCode;
    private List<PlayerLoadout.DeployedAmmo> deployedAmmos = new ArrayList<>();

    public PlayerSlot(String userCode) {
        this.userCode = userCode;
    }

    public String getUserCode() {
        return userCode;
    }

    public long getEntityId() {
        return entityId;
    }

    public void setEntityId(long entityId) {
        this.entityId = entityId;
    }

    public String getEntityCode() {
        return entityCode;
    }

    public void setEntityCode(String entityCode) {
        this.entityCode = entityCode;
    }

    public long getLastProcessedSeq() {
        return lastProcessedSeq;
    }

    public void setLastProcessedSeq(long lastProcessedSeq) {
        this.lastProcessedSeq = lastProcessedSeq;
    }

    /**
     * 尝试接受新的客户端 seq：仅严格大于已处理序号才接受。
     */
    public boolean acceptSeq(long seq) {
        if (seq <= lastProcessedSeq) {
            return false;
        }
        this.lastProcessedSeq = seq;
        return true;
    }

    public boolean isReady() {
        return ready;
    }

    public void setReady(boolean ready) {
        this.ready = ready;
    }

    public String getArmorId() {
        return armorId;
    }

    public void setArmorId(String armorId) {
        this.armorId = armorId;
    }

    public String getArmorItemCode() {
        return armorItemCode;
    }

    public void setArmorItemCode(String armorItemCode) {
        this.armorItemCode = armorItemCode;
    }

    public List<PlayerLoadout.DeployedAmmo> getDeployedAmmos() {
        return deployedAmmos;
    }

    public void setDeployedAmmos(List<PlayerLoadout.DeployedAmmo> deployedAmmos) {
        this.deployedAmmos = deployedAmmos == null ? new ArrayList<>() : new ArrayList<>(deployedAmmos);
    }

    public List<String> getDeployedWeaponCodes() {
        return deployedWeaponCodes;
    }

    public void setDeployedWeaponCodes(List<String> deployedWeaponCodes) {
        this.deployedWeaponCodes = deployedWeaponCodes == null ? new ArrayList<>() : new ArrayList<>(deployedWeaponCodes);
    }

    public boolean isDead() {
        return dead;
    }

    public void setDead(boolean dead) {
        this.dead = dead;
    }

    public boolean isSettled() {
        return settled;
    }

    public void setSettled(boolean settled) {
        this.settled = settled;
    }

    public boolean isConnected() {
        return connected;
    }

    public void setConnected(boolean connected) {
        this.connected = connected;
    }
}
