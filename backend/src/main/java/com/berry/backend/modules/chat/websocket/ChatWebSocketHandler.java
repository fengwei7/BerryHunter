package com.berry.backend.modules.chat.websocket;

import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.modules.chat.dto.SendMessageDTO;
import com.berry.backend.modules.chat.exception.ChatErrorCode;
import com.berry.backend.modules.chat.service.ChatMessageService;
import com.berry.backend.modules.chat.vo.MessageVO;
import com.berry.backend.modules.chat.websocket.payload.ErrorPayload;
import com.berry.backend.modules.chat.websocket.payload.MessageAckPayload;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Collections;

/**
 * WS 入口：分发 ping / msg.send / msg.recall / read，业务逻辑与 HTTP 共用 Service
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private final WebSocketSessionManager sessionManager;
    private final ChatMessageService chatMessageService;
    private final ObjectMapper objectMapper;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        Long userId = (Long) session.getAttributes().get(ChatHandshakeInterceptor.ATTR_USER_ID);
        if (userId == null) {
            closeQuietly(session);
            return;
        }
        sessionManager.register(userId, session);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        Long userId = (Long) session.getAttributes().get(ChatHandshakeInterceptor.ATTR_USER_ID);
        if (userId == null) {
            closeQuietly(session);
            return;
        }
        sessionManager.touch(session);

        String clientMsgId = null;
        try {
            JsonNode root = objectMapper.readTree(message.getPayload());
            String type = root.path("type").asText("");
            JsonNode data = root.path("data");
            switch (type) {
                case WsTypeConstants.PING:
                    sessionManager.sendToSession(session, new WsEnvelope(WsTypeConstants.PONG, Collections.emptyMap()));
                    break;
                case WsTypeConstants.MSG_SEND:
                    clientMsgId = data.path("clientMsgId").asText(null);
                    handleSend(session, userId, data);
                    break;
                case WsTypeConstants.MSG_RECALL:
                    chatMessageService.recall(requireText(data, "conversationCode"),
                            requireText(data, "messageCode"), userId);
                    break;
                case WsTypeConstants.READ:
                    chatMessageService.reportRead(requireText(data, "conversationCode"),
                            requireLong(data, "readSeq"), userId);
                    break;
                default:
                    sendError(session, 400, "未知帧类型: " + type, null);
            }
        } catch (BusinessException e) {
            sendError(session, e.getCode(), e.getMessage(), clientMsgId);
        } catch (Exception e) {
            log.warn("WS frame handle failed: user={}, payload={}", userId, message.getPayload(), e);
            sendError(session, 400, "消息格式非法", clientMsgId);
        }
    }

    private void handleSend(WebSocketSession session, Long userId, JsonNode data) throws Exception {
        SendMessageDTO dto = objectMapper.treeToValue(data, SendMessageDTO.class);
        if (dto.getConversationCode() == null || dto.getClientMsgId() == null
                || dto.getContentType() == null || dto.getContent() == null) {
            throw new BusinessException(ChatErrorCode.WS_PARAM_INCOMPLETE);
        }
        MessageVO vo = chatMessageService.send(dto, userId);
        // ACK 只回发送端；msg.new 广播（含本端）由 Service 事务提交后投递，前端按 code 去重
        MessageAckPayload ack = new MessageAckPayload(dto.getClientMsgId(), vo.getCode(),
                vo.getConversationCode(), vo.getSeq(), vo.getCreateTime());
        sessionManager.sendToSession(session, new WsEnvelope(WsTypeConstants.MSG_ACK, ack));
    }

    private Long requireLong(JsonNode data, String field) {
        if (!data.hasNonNull(field)) {
            throw new BusinessException(ChatErrorCode.WS_PARAM_MISSING, field);
        }
        return data.get(field).asLong();
    }

    private String requireText(JsonNode data, String field) {
        if (!data.hasNonNull(field)) {
            throw new BusinessException(ChatErrorCode.WS_PARAM_MISSING, field);
        }
        return data.get(field).asText();
    }

    private void sendError(WebSocketSession session, int code, String msg, String clientMsgId) {
        ErrorPayload payload = new ErrorPayload(code, msg, clientMsgId);
        sessionManager.sendToSession(session, new WsEnvelope(WsTypeConstants.ERROR, payload));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessionManager.unregister(session);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.debug("WS transport error: session={}, err={}", session.getId(), exception.getMessage());
        closeQuietly(session);
    }

    private void closeQuietly(WebSocketSession session) {
        try {
            session.close(CloseStatus.SERVER_ERROR);
        } catch (Exception e) {
            log.debug("WS close failed: {}", e.getMessage());
        } finally {
            sessionManager.unregister(session);
        }
    }
}