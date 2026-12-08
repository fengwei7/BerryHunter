package com.berry.backend.modules.chat.service;

import com.berry.backend.modules.chat.dto.ChannelCreateDTO;
import com.berry.backend.modules.chat.dto.ConversationUpdateDTO;
import com.berry.backend.modules.chat.dto.GroupCreateDTO;
import com.berry.backend.modules.chat.vo.ChannelSearchVO;
import com.berry.backend.modules.chat.vo.ConversationVO;

import java.util.List;

public interface ChatConversationService {

    /** 幂等创建/返回单聊会话 */
    ConversationVO createSingle(String targetUserCode, Long me);

    ConversationVO createGroup(GroupCreateDTO dto, Long me);

    ConversationVO createChannel(ChannelCreateDTO dto, Long me);

    /** 我的会话列表（含未读数/最后消息），按最后消息时间倒序 */
    List<ConversationVO> listMy(Long me);

    /** 改名/简介（owner/admin） */
    ConversationVO update(String conversationCode, ConversationUpdateDTO dto, Long me);

    /** 解散（owner） */
    void dissolve(String conversationCode, Long me);

    /** 退出（owner 不可退） */
    void quit(String conversationCode, Long me);

    /** 订阅公开频道；inviteCode 本期预留忽略（将来私密频道凭码订阅） */
    ConversationVO subscribe(String conversationCode, String inviteCode, Long me);

    List<ChannelSearchVO> searchChannels(String keyword, Long me);
}