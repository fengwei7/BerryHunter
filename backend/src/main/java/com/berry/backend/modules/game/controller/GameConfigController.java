package com.berry.backend.modules.game.controller;

import com.berry.backend.common.constants.ApiConstants;
import com.berry.backend.common.vo.Result;
import com.berry.backend.modules.game.entity.GameConfigVersion;
import com.berry.backend.modules.game.service.GameConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 游戏配置表接口
 */
@Slf4j
@RestController
@RequestMapping(ApiConstants.API + "/game/config")
@RequiredArgsConstructor
public class GameConfigController {

    private final GameConfigService gameConfigService;

    /**
     * 获取所有配置表版本号
     */
    @GetMapping("/version")
    public Result<Map<String, String>> version() {
        return Result.success(gameConfigService.getAllVersions());
    }

    /**
     * 手动刷新配置缓存（修改配置表 content 后重启或调用此接口生效）
     */
    @PostMapping("/refresh")
    public Result<Map<String, String>> refresh() {
        gameConfigService.refreshCache();
        return Result.success(gameConfigService.getAllVersions());
    }

    /**
     * 获取单张配置表
     */
    @GetMapping("/{name}")
    public Result<GameConfigVersion> getByName(@PathVariable String name) {
        return Result.success(gameConfigService.getByName(name));
    }
}
