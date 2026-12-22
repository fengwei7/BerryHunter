package com.berry.backend.modules.game.service;

import com.berry.backend.modules.game.entity.PlayerCharacter;
import com.berry.backend.modules.game.entity.PlayerHideout;

/**
 * 游戏存档服务
 */
public interface GameSaveService {

    /**
     * 加载或初始化玩家藏身处存档
     */
    PlayerHideout loadOrCreateHideout(Long userId);

    /**
     * 加载或初始化玩家角色属性
     */
    PlayerCharacter loadOrCreateCharacter(Long userId);

    /**
     * 增量同步藏身处（乐观锁）
     *
     * @param userId      用户ID
     * @param changes     变更内容JSON
     * @param baseVersion 客户端基于的版本号
     * @return 最新存档
     */
    PlayerHideout syncHideout(Long userId, String changes, Integer baseVersion);
}
