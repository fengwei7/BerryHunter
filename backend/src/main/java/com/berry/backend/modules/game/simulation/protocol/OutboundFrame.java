package com.berry.backend.modules.game.simulation.protocol;

/**
 * 模拟层出站帧（与具体传输层解耦）。
 */
public record OutboundFrame(String type, Object data) {
}
