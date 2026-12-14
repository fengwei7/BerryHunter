package com.berry.backend.modules.chat.vo;

import lombok.Data;

import java.util.List;

/**
 * 会话在线成员列表（含统计）。
 */
@Data
public class OnlineMemberListVO {

    /** 成员明细 */
    private List<MemberVO> members;

    /** 成员总数 */
    private Integer total;

    /** 当前在线人数 */
    private Integer onlineCount;
}
