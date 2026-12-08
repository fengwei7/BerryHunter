package com.berry.backend.modules.chat.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 图片消息 content 结构（落库 JSON，协议字段与前端一致）。
 * 存储只含 fileCode（不存 url），下发前由 convert 注入 url 以兼容 OSS 迁移
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ImageMessageContent {

    private String fileCode;

    private String url;

    private Integer width;

    private Integer height;

    private Long size;
}