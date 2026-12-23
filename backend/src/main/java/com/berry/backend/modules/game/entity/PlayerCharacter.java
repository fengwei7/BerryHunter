package com.berry.backend.modules.game.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.berry.backend.common.base.BaseEntity;
import com.berry.backend.common.mybatis.JsonbTypeHandler;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 角色属性与技能
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "t_game_character", autoResultMap = true)
public class PlayerCharacter extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 关联 t_sys_user.id */
    private Long userId;

    /** 最大生命值 */
    private Integer healthMax;

    /** 最大耐力值 */
    private Integer staminaMax;

    /** 最大负重（kg） */
    private Integer carryWeightMax;

    /** 技能经验 JSON，如 {"endurance":1200, "strength":800} */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String skills;

    /** 累计统计 JSON，如 {"totalRaids":50, "deaths":20} */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String stats;
}
