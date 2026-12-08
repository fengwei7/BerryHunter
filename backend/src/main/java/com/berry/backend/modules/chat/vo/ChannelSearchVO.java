package com.berry.backend.modules.chat.vo;

import lombok.Data;

/**
 * 频道搜索结果项（以 code 对外）
 */
@Data
public class ChannelSearchVO {

    private String code;

    private String name;

    private String description;

    private Long memberCount;

    /** 当前用户是否已订阅 */
    private Boolean subscribed;
}