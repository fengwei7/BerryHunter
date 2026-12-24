package com.berry.backend.modules.game.service;

import com.berry.backend.modules.game.entity.PlayerCharacter;
import com.berry.backend.modules.game.entity.PlayerHideout;
import com.berry.backend.modules.game.simulation.combat.PlayerLoadout;
import com.berry.backend.modules.game.vo.TraderCatalogVO;
import com.berry.backend.modules.game.vo.WorkbenchCatalogVO;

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

    /**
     * 从藏身处仓库构建本次出击带入的武器（主武器优先，最多 2 把）。
     * 进入战局前调用，不在此处扣减仓库；阵亡/迷失在结算时扣除对应物品实例。
     */
    PlayerLoadout loadDeploymentLoadout(Long userId);

    TraderCatalogVO traderCatalog(Long userId);

    PlayerHideout buyFromTrader(Long userId, String itemId);

    PlayerHideout sellToTrader(Long userId, String itemInstanceCode);

    WorkbenchCatalogVO workbenchCatalog(Long userId);

    PlayerHideout installWeaponMod(Long userId, String itemInstanceCode, String modId);

    PlayerHideout removeWeaponMod(Long userId, String itemInstanceCode, String modId);

    PlayerHideout repairWeapon(Long userId, String itemInstanceCode);
}
