package com.berry.backend.modules.chat.vo;

import lombok.Data;

/**
 * 会话成员项（以 userCode 对外）
 */
@Data
public class MemberVO {

    private String userCode;

    private String username;

    private String nickname;

    private String avatar;

    /** 0成员 / 1管理员 / 2拥有者 */
    private Integer role;

    private Long lastReadSeq;

    /** 是否在线 */
    private Boolean online;
}