package com.berry.backend.modules.game.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.berry.backend.common.base.BaseEntity;
import com.berry.backend.common.mybatis.JsonbTypeHandler;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 玩家藏身处存档
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "t_game_hideout", autoResultMap = true)
public class PlayerHideout extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 关联 t_sys_user.id */
    private Long userId;

    /** 卢布 */
    private Long rubles;

    /** 藏身处整体等级 */
    private Integer hideoutLevel;

    /** 各设施等级 JSON，如 {"workbench":2, "stash":3} */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String facilityLevels;

    /** 保险箱尺寸（格子数） */
    private Integer safeBoxSize;

    /** 仓库物品 JSON */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String stashItems;

    /** 装备预设 JSON */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String loadoutPresets;

    /** 初始装备发放版本（0=未发放，1=已发放一次） */
    private Integer initialGearVersion;
}
