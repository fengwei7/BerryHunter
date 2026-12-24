package com.berry.backend.modules.game.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.berry.backend.common.constants.ApiConstants;
import com.berry.backend.common.vo.Result;
import com.berry.backend.modules.game.convert.GameConvert;
import com.berry.backend.modules.game.dto.RepairWeaponDTO;
import com.berry.backend.modules.game.dto.WeaponModActionDTO;
import com.berry.backend.modules.game.entity.PlayerCharacter;
import com.berry.backend.modules.game.entity.PlayerHideout;
import com.berry.backend.modules.game.service.GameSaveService;
import com.berry.backend.modules.game.vo.HideoutVO;
import com.berry.backend.modules.game.vo.WorkbenchCatalogVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 藏身处工作台武器改装接口（服务端扣费、槽位校验、配置驱动配件）。
 */
@RestController
@RequestMapping(ApiConstants.API + "/game/workbench")
@RequiredArgsConstructor
public class GameWorkbenchController {

    private final GameSaveService gameSaveService;
    private final GameConvert gameConvert;

    @GetMapping("/mods")
    public Result<WorkbenchCatalogVO> mods() {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.success(gameSaveService.workbenchCatalog(userId));
    }

    @PostMapping("/install")
    public Result<HideoutVO> install(@RequestBody WeaponModActionDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        PlayerHideout hideout = gameSaveService.installWeaponMod(userId,
                dto.getItemInstanceCode(), dto.getModId());
        PlayerCharacter character = gameSaveService.loadOrCreateCharacter(userId);
        return Result.success(gameConvert.toHideoutVO(hideout, character));
    }

    @PostMapping("/repair")
    public Result<HideoutVO> repair(@RequestBody RepairWeaponDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        PlayerHideout hideout = gameSaveService.repairWeapon(userId, dto.getItemInstanceCode());
        PlayerCharacter character = gameSaveService.loadOrCreateCharacter(userId);
        return Result.success(gameConvert.toHideoutVO(hideout, character));
    }

    @PostMapping("/remove")
    public Result<HideoutVO> remove(@RequestBody WeaponModActionDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        PlayerHideout hideout = gameSaveService.removeWeaponMod(userId,
                dto.getItemInstanceCode(), dto.getModId());
        PlayerCharacter character = gameSaveService.loadOrCreateCharacter(userId);
        return Result.success(gameConvert.toHideoutVO(hideout, character));
    }
}
