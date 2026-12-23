package com.berry.backend.modules.game.websocket;

import tools.jackson.databind.JsonNode;

/**
 * 解码后的游戏帧（保留原始 wire type 与 JSON data）。
 */
public record GameFrame(String type, JsonNode data) {
}
