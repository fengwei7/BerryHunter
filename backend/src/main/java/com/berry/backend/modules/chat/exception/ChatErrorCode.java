package com.berry.backend.modules.chat.exception;

import com.berry.backend.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * IM 聊天模块错误码枚举。
 * <p>
 * 覆盖会话、消息、成员等聊天域的业务异常。
 */
@Getter
@RequiredArgsConstructor
public enum ChatErrorCode implements ErrorCode {

    // ----- 会话相关 -----
    CONVERSATION_NOT_FOUND(404, "会话不存在"),
    CONVERSATION_TYPE_NOT_SUPPORTED(400, "该会话类型不支持此操作"),
    SINGLE_CHAT_WITH_SELF(400, "不能和自己发起单聊"),
    CHANNEL_SUBSCRIBE_DENIED(403, "私密频道暂不支持订阅"),
    ONLY_CHANNEL_CAN_SUBSCRIBE(400, "仅频道支持订阅"),
    OWNER_CANNOT_QUIT(400, "拥有者不能退出，请解散会话"),
    GROUP_NAME_TOO_LONG(400, "群名称不能超过 %d 字符"),
    GROUP_MEMBER_LIMIT(400, "群成员不能超过 %d 人"),
    SINGLE_CHAT_CANNOT_INVITE(400, "单聊不支持邀请成员"),

    // ----- 成员相关 -----
    MEMBER_NOT_FOUND(404, "目标不是会话成员"),
    NOT_CONVERSATION_MEMBER(403, "不是会话成员"),
    CANNOT_REMOVE_OWNER(403, "不能移除拥有者"),
    ONLY_OWNER_CAN_REMOVE_ADMIN(403, "只有拥有者可以移除管理员"),
    CANNOT_CHANGE_OWNER_ROLE(400, "不能变更拥有者角色"),
    CANNOT_KICK_SELF(400, "踢出自己请使用退出"),
    TARGET_USER_NOT_FOUND(404, "目标用户不存在"),
    TARGET_USER_NOT_ENABLED(400, "用户不存在或已禁用"),
    TARGET_USER_DISABLED(400, "用户不存在或已禁用: %s"),
    MEMBER_LIST_EMPTY(400, "成员列表不能为空"),

    // ----- 消息相关 -----
    MESSAGE_NOT_FOUND(404, "消息不存在"),
    MESSAGE_ALREADY_RECALL(400, "消息已撤回"),
    SYSTEM_MESSAGE_CANNOT_RECALL(400, "系统提示不可撤回"),
    RECALL_TIME_LIMIT(403, "只能撤回本人 %d 分钟内的消息"),
    MESSAGE_CONTENT_EMPTY(400, "消息内容不能为空"),
    MESSAGE_TOO_LONG(400, "文本消息不能超过 %d 字符"),
    MESSAGE_TYPE_NOT_SUPPORTED(400, "不支持的消息类型"),
    IMAGE_FORMAT_INVALID(400, "图片消息格式非法"),
    IMAGE_MISSING_FILE_CODE(400, "图片消息缺少 fileCode"),
    READ_SEQ_INVALID(400, "readSeq 非法"),
    SEQ_PARAM_CONFLICT(400, "beforeSeq 与 afterSeq 不能同时传"),
    SEARCH_KEYWORD_EMPTY(400, "搜索关键词不能为空"),

    // ----- 权限相关 -----
    CHANNEL_PUBLISH_DENIED(403, "频道仅管理员可发布"),
    OPERATION_DENIED(403, "无权执行该操作"),

    // ----- WebSocket 相关 -----
    WS_PARAM_INCOMPLETE(400, "msg.send 参数不完整"),
    WS_PARAM_MISSING(400, "缺少参数: %s");

    private final int code;
    private final String message;
}
