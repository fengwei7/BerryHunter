package com.berry.backend.modules.chat.service;

import com.berry.backend.modules.chat.dto.SendMessageDTO;
import com.berry.backend.modules.chat.vo.MessageVO;

import java.time.LocalDateTime;
import java.util.List;

public interface ChatMessageService {

    /** 发送消息（WS 与 HTTP 共用）：幂等落库 + 事务提交后投递 */
    MessageVO send(SendMessageDTO dto, Long senderId);

    /** 写系统提示消息（群事件占用 seq，离线成员靠增量拉取补齐） */
    void sendTip(Long conversationId, String text);

    /** 翻页：beforeSeq 向上翻页 / afterSeq 增量补拉，二选一；均为空取最新 */
    List<MessageVO> page(String conversationCode, Long beforeSeq, Long afterSeq, Integer limit, Long userId);

    /** 撤回（本人 2 分钟内；群 owner/admin、频道 owner 不限时） */
    void recall(String conversationCode, String messageCode, Long operatorId);

    /** 撤回增量补偿：since 之后被撤回的消息 code */
    List<String> recalledSince(String conversationCode, LocalDateTime since, Long userId);

    /** 已读上报：水位只增不减；单聊推送 read.update 给对方 */
    void reportRead(String conversationCode, Long readSeq, Long userId);

    /** 关键词搜索历史消息 */
    List<MessageVO> search(String conversationCode, String keyword, Integer limit, Long userId);
}