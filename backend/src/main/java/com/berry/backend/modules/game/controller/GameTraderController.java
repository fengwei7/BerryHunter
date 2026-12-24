package com.berry.backend.modules.game.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.berry.backend.common.constants.ApiConstants;
import com.berry.backend.common.vo.Result;
import com.berry.backend.modules.game.convert.GameConvert;
import com.berry.backend.modules.game.dto.TradeBuyDTO;
import com.berry.backend.modules.game.dto.TradeSellDTO;
import com.berry.backend.modules.game.entity.PlayerCharacter;
import com.berry.backend.modules.game.entity.PlayerHideout;
import com.berry.backend.modules.game.service.GameSaveService;
import com.berry.backend.modules.game.vo.HideoutVO;
import com.berry.backend.modules.game.vo.TraderCatalogVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 藏身处商人交易接口（服务端权威定价与仓库变更）。
 */
@RestController
@RequestMapping(ApiConstants.API + "/game/trader")
@RequiredArgsConstructor
public class GameTraderController {

    private final GameSaveService gameSaveService;
    private final GameConvert gameConvert;

    @GetMapping("/catalog")
    public Result<TraderCatalogVO> catalog() {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.success(gameSaveService.traderCatalog(userId));
    }

    @PostMapping("/buy")
    public Result<HideoutVO> buy(@RequestBody TradeBuyDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        PlayerHideout hideout = gameSaveService.buyFromTrader(userId, dto.getItemId());
        PlayerCharacter character = gameSaveService.loadOrCreateCharacter(userId);
        return Result.success(gameConvert.toHideoutVO(hideout, character));
    }

    @PostMapping("/sell")
    public Result<HideoutVO> sell(@RequestBody TradeSellDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        PlayerHideout hideout = gameSaveService.sellToTrader(userId, dto.getItemInstanceCode());
        PlayerCharacter character = gameSaveService.loadOrCreateCharacter(userId);
        return Result.success(gameConvert.toHideoutVO(hideout, character));
    }
}
