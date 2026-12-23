package com.berry.backend.modules.game.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.berry.backend.common.base.BaseEntity;
import com.berry.backend.common.mybatis.JsonbTypeHandler;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 配置表版本（热更新用）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "t_game_config_version", autoResultMap = true)
public class GameConfigVersion extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 配置名，如 weapons、attachments、ammo */
    private String configName;

    /** 配置版本号，如 20241222-1 */
    private String configVersion;

    /** 内容 SHA256 */
    private String contentHash;

    /** 配置内容 JSON */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String content;
}
