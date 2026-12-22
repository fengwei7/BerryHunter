package com.berry.backend.modules.game.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.berry.backend.modules.game.entity.GameConfigVersion;

import java.util.Map;

/**
 * 游戏配置表服务
 */
public interface GameConfigService extends IService<GameConfigVersion> {

    /**
     * 获取所有配置表版本号
     */
    Map<String, String> getAllVersions();

    /**
     * 获取单张配置表内容
     */
    GameConfigVersion getByName(String name);
}
