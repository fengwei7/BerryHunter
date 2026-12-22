package com.berry.backend.modules.game.dto;

import lombok.Data;

/**
 * 战局结算入参
 */
@Data
public class RaidResultDTO {

    /** 战局唯一ID */
    private String raidId;

    /** 地图模板ID */
    private String mapId;

    /** 地图种子 */
    private String mapSeed;

    /** 战局状态：extracted/died/missing */
    private String status;

    /** 持续时间（秒） */
    private Integer duration;

    /** 带出物品 JSON */
    private String lootItems;

    /** 丢失物品 JSON */
    private String lostItems;

    /** 获得经验 JSON */
    private String expGained;
}
