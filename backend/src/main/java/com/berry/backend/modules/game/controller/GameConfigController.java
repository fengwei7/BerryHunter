package com.berry.backend.modules.game.controller;

import com.berry.backend.common.constants.ApiConstants;
import com.berry.backend.common.vo.Result;
import com.berry.backend.modules.game.dto.GameConfigSaveDTO;
import com.berry.backend.modules.game.entity.GameConfigVersion;
import com.berry.backend.modules.game.service.GameConfigService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 游戏配置表管理接口：查询 / 新增 / 更新 / 删除 / 刷新内存缓存。
 * 供前端管理后台可视化维护配置 JSON 使用。
 */
@Slf4j
@RestController
@RequestMapping(ApiConstants.API + "/game/config")
@RequiredArgsConstructor
public class GameConfigController {

    private final GameConfigService gameConfigService;

    /** 配置表列表（含 content 原始 JSON 字符串） */
    @GetMapping("/list")
    public Result<List<GameConfigVersion>> list() {
        return Result.success(gameConfigService.listConfigs());
    }

    /** 获取所有配置表版本号 */
    @GetMapping("/version")
    public Result<Map<String, String>> version() {
        return Result.success(gameConfigService.getAllVersions());
    }

    /** 获取单张配置表 */
    @GetMapping("/{name}")
    public Result<GameConfigVersion> getByName(@PathVariable String name) {
        return Result.success(gameConfigService.getByName(name));
    }

    /** 新增配置表 */
    @PostMapping
    public Result<GameConfigVersion> create(@Valid @RequestBody GameConfigSaveDTO dto) {
        return Result.success(gameConfigService.createConfig(dto));
    }

    /** 更新配置表内容/版本，并立即刷新内存缓存 */
    @PutMapping("/{name}")
    public Result<GameConfigVersion> update(@PathVariable String name,
                                            @Valid @RequestBody GameConfigSaveDTO dto) {
        return Result.success(gameConfigService.updateConfig(name, dto));
    }

    /** 删除非核心扩展配置表 */
    @DeleteMapping("/{name}")
    public Result<Void> delete(@PathVariable String name) {
        gameConfigService.deleteConfig(name);
        return Result.success();
    }

    /** 手动刷新配置缓存 */
    @PostMapping("/refresh")
    public Result<Map<String, String>> refresh() {
        gameConfigService.refreshCache();
        return Result.success(gameConfigService.getAllVersions());
    }
}
