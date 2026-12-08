package com.berry.backend.modules.chat.vo;

import lombok.Data;

/**
 * 聊天场景的用户摘要（以 code 对外，不暴露内部 id）
 */
@Data
public class ChatUserVO {

    private String code;

    private String username;

    private String nickname;

    private String avatar;
}