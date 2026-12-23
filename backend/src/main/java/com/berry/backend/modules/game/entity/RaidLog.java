package com.berry.backend.modules.game.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.berry.backend.common.base.BaseEntity;
import com.berry.backend.common.mybatis.JsonbTypeHandler;
import com.berry.backend.modules.game.enums.RaidLogStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 战局日志实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "t_game_raid_log", autoResultMap = true)
public class RaidLog extends BaseEntity {

    private static final long serialVersionUID = 1L;

    private Long userId;

    /** 对外战局编码（数据库列 raid_id） */
    @TableField("raid_id")
    private String raidCode;

    private String mapId;

    private String mapSeed;

    private Integer durationSeconds;

    private RaidLogStatus status;

    private Long lootValue;

    private Integer killsAi;

    private Integer killsPlayer;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String lootItems;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String lostItems;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String expGained;

    private String configVersion;

    private String layoutHash;

    private String mapMode;
}
