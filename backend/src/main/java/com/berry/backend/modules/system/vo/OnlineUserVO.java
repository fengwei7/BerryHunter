package com.berry.backend.modules.system.vo;

import lombok.Data;

/**
 * 在线用户视图对象
 */
@Data
public class OnlineUserVO {

    private Long userId;

    private String username;

    private String nickname;

    /** 当前持有的 WS 会话数（多端在线） */
    private Integer sessionCount;
}
