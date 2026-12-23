package com.berry.backend.modules.game.simulation.protocol;

/**
 * 出站投递目标（对外使用 userCode）。
 */
public record OutboundDelivery(String userCode, OutboundFrame frame) {
}
