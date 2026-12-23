package com.berry.backend.modules.game.simulation.event;

/**
 * 房间内噪音事件（枪声/爆炸等），供 AI 听觉感知订阅。
 */
public record NoiseEvent(double x, double y, double radius, String sourceCode) {
}
