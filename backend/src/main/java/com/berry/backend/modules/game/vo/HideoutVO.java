package com.berry.backend.modules.game.vo;

import lombok.Data;

/**
 * 藏身处存档出参
 */
@Data
public class HideoutVO {

    /** 用户编码（对外标识） */
    private String userCode;

    /** 卢布 */
    private Long rubles;

    /** 藏身处整体等级 */
    private Integer hideoutLevel;

    /** 各设施等级 JSON */
    private String facilityLevels;

    /** 保险箱尺寸 */
    private Integer safeBoxSize;

    /** 仓库物品 JSON */
    private String stashItems;

    /** 装备预设 JSON */
    private String loadoutPresets;

    /** 最大生命值 */
    private Integer healthMax;

    /** 最大耐力值 */
    private Integer staminaMax;

    /** 最大负重 */
    private Integer carryWeightMax;

    /** 技能经验 JSON */
    private String skills;

    /** 累计统计 JSON */
    private String stats;

    /** 乐观锁版本号 */
    private Integer version;
}
