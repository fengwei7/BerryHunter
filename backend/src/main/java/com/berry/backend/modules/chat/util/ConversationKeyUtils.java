package com.berry.backend.modules.chat.util;

/**
 * 单聊会话 key 工具：负责 singleKey 的生成与解析。
 * <p>
 * singleKey 格式：{smallUserId}:{largeUserId}，确保双方生成的 key 一致。
 */
public final class ConversationKeyUtils {

    private ConversationKeyUtils() {
    }

    /**
     * 根据双方 userId 生成 singleKey
     */
    public static String buildSingleKey(Long a, Long b) {
        if (a == null || b == null) {
            return null;
        }
        return Math.min(a, b) + ":" + Math.max(a, b);
    }

    /**
     * 从 singleKey 中解析对方 userId
     */
    public static Long parsePeerId(String singleKey, Long myId) {
        if (singleKey == null || myId == null) {
            return null;
        }
        String[] parts = singleKey.split(":");
        if (parts.length != 2) {
            return null;
        }
        try {
            long a = Long.parseLong(parts[0]);
            long b = Long.parseLong(parts[1]);
            return myId == a ? b : a;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
