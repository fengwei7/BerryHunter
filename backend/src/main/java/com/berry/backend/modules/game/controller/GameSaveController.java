package com.berry.backend.modules.game.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.berry.backend.common.constants.ApiConstants;
import com.berry.backend.common.vo.Result;
import com.berry.backend.modules.game.convert.GameConvert;
import com.berry.backend.modules.game.dto.RaidResultDTO;
import com.berry.backend.modules.game.dto.SyncHideoutDTO;
import com.berry.backend.modules.game.entity.PlayerCharacter;
import com.berry.backend.modules.game.entity.PlayerHideout;
import com.berry.backend.modules.game.service.GameSaveService;
import com.berry.backend.modules.game.vo.HideoutVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 游戏存档接口
 */
@Slf4j
@RestController
@RequestMapping(ApiConstants.API + "/game/save")
@RequiredArgsConstructor
public class GameSaveController {

    private final GameSaveService gameSaveService;
    private final GameConvert gameConvert;

    /**
     * 拉取完整存档
     */
    @GetMapping("/load")
    public Result<HideoutVO> load() {
        Long userId = StpUtil.getLoginIdAsLong();
        PlayerHideout hideout = gameSaveService.loadOrCreateHideout(userId);
        PlayerCharacter character = gameSaveService.loadOrCreateCharacter(userId);
        return Result.success(gameConvert.toHideoutVO(hideout, character));
    }

    /**
     * 增量同步藏身处（乐观锁）
     */
    @PostMapping("/sync")
    public Result<HideoutVO> sync(@RequestBody SyncHideoutDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        PlayerHideout hideout = gameSaveService.syncHideout(userId, dto.getChanges(), dto.getBaseVersion());
        PlayerCharacter character = gameSaveService.loadOrCreateCharacter(userId);
        return Result.success(gameConvert.toHideoutVO(hideout, character));
    }

    /**
     * 上传战局结算
     */
    @PostMapping("/raidResult")
    public Result<HideoutVO> raidResult(@RequestBody RaidResultDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        // TODO: MVP1 简化处理，实际应解析战局结果并更新存档
        PlayerHideout hideout = gameSaveService.loadOrCreateHideout(userId);
        PlayerCharacter character = gameSaveService.loadOrCreateCharacter(userId);
        return Result.success(gameConvert.toHideoutVO(hideout, character));
    }
}
