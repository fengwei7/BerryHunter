package com.berry.backend.modules.game.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 游戏配置表新增/更新入参（content 为 JSON 字符串）。
 */
@Data
public class GameConfigSaveDTO {

    /** 新增时必填；更新时以路径参数为准 */
    private String configName;

    @NotBlank(message = "配置版本号不能为空")
    private String configVersion;

    @NotBlank(message = "配置内容不能为空")
    private String content;
}
