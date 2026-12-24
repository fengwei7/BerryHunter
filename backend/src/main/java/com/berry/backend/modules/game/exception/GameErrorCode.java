package com.berry.backend.modules.game.exception;

import com.berry.backend.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 游戏模块错误码枚举
 */
@Getter
@RequiredArgsConstructor
public enum GameErrorCode implements ErrorCode {

    // 存档相关
    SAVE_NOT_FOUND(404, "存档不存在"),
    SAVE_VERSION_CONFLICT(409, "存档版本冲突，请刷新后重试"),
    SAVE_SYNC_FAILED(500, "存档同步失败"),
    SAVE_INVALID_DATA(400, "存档变更数据非法"),

    // 战局相关
    RAID_IN_PROGRESS(409, "已有进行中的战局"),
    RAID_NOT_FOUND(404, "战局不存在"),
    ROOM_NOT_FOUND(404, "房间不存在"),
    ROOM_FULL(409, "房间已满员"),
    ROOM_NOT_WAITING(409, "房间已开始或结束"),
    NO_WEAPON(400, "仓库中没有可用武器，无法出击"),

    // 物品/经济相关
    INSUFFICIENT_FUNDS(400, "资金不足"),
    INVENTORY_FULL(400, "仓库空间不足"),
    ITEM_NOT_FOUND(404, "物品不存在"),
    TRADE_NOT_ALLOWED(400, "该物品不可交易"),
    MOD_NOT_ALLOWED(400, "该武器无法安装此配件"),
    MOD_SLOT_OCCUPIED(409, "该配件槽位已安装其他配件"),
    WEAPON_NOT_DAMAGED(400, "武器耐久已满，无需维修"),

    // 商人/任务相关
    TRADER_NOT_FOUND(404, "商人不存在"),
    QUEST_NOT_FOUND(404, "任务不存在"),
    QUEST_PREREQUISITE_NOT_MET(403, "前置任务未完成"),
    QUEST_ALREADY_COMPLETED(409, "任务已完成"),
    LOYALTY_LEVEL_TOO_LOW(403, "好感度等级不足"),

    // 配置表相关
    CONFIG_NOT_FOUND(404, "配置表不存在"),
    CONFIG_INVALID(400, "配置内容非法"),
    CONFIG_ALREADY_EXISTS(409, "配置表已存在"),
    CONFIG_TABLE_REQUIRED(400, "核心配置表不允许删除"),

    // WS 相关
    WS_NOT_IN_ROOM(400, "未加入房间"),
    WS_INVALID_INPUT(400, "输入参数非法"),
    WS_UNKNOWN_MESSAGE(400, "未知消息类型"),
    WS_SIMULATION_ERROR(500, "游戏模拟内部错误");

    private final int code;
    private final String message;
}
