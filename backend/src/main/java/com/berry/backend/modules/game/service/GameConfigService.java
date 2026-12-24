package com.berry.backend.modules.game.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.berry.backend.modules.game.entity.GameConfigVersion;
import com.berry.backend.modules.game.simulation.config.ConfigSnapshot;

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

    /**
     * 加载不可变配置快照（房间开局时绑定，整局不变）
     */
    ConfigSnapshot loadSnapshot();

    /** 重新从数据库加载并解析全部配置表到缓存 */
    void refreshCache();
}
