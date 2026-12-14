package com.berry.backend.modules.chat.service;

import com.berry.backend.modules.chat.dto.AdminGrantDTO;
import com.berry.backend.modules.chat.entity.ChatConversation;
import com.berry.backend.modules.chat.enums.JoinSource;
import com.berry.backend.modules.chat.enums.MemberRole;
import com.berry.backend.modules.chat.vo.MemberVO;
import com.berry.backend.modules.chat.vo.OnlineMemberListVO;

import java.util.List;

public interface ChatMemberService {

    /**
     * 用户进入会话的唯一入口（邀请链接/审批入群等新入口在 JoinSource 中扩展）
     */
    void join(Long userId, ChatConversation conv, MemberRole role, JoinSource source);

    List<MemberVO> listMembers(String conversationCode, Long userId);

    /** 邀请成员（owner/admin），写加入 tip */
    void addMembers(String conversationCode, List<String> userCodes, Long operatorId);

    /** 踢人（owner/admin），写移除 tip + 通知被踢者 */
    void kick(String conversationCode, String targetUserCode, Long operatorId);

    /** 设/撤管理员（仅 owner） */
    void setAdmin(String conversationCode, AdminGrantDTO dto, Long operatorId);

    /**
     * 查询会话在线成员列表（含在线状态标记及统计）。
     * 群成员自然可见，无需额外权限校验。
     */
    OnlineMemberListVO listOnlineMembers(String conversationCode, Long userId);
}