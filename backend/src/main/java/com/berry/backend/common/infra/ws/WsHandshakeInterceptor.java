package com.berry.backend.common.infra.ws;

import cn.dev33.satoken.stp.StpUtil;
import com.berry.backend.modules.system.domain.User;
import com.berry.backend.modules.system.domain.assembler.UserDomainAssembler;
import com.berry.backend.modules.system.entity.SysUser;
import com.berry.backend.modules.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

/**
 * 通用 WS 握手鉴权：/ws/chat?token={sa-token} 或 /ws/game?token={sa-token}
 * <p>
 * SaTokenConfig 已放行 /ws/**，由此拦截器自行校验；
 * 校验通过后把 userId（内部使用）和 userCode（对外标识）放入 session attributes 供 Handler 使用。
 * <p>
 * <b>注意</b>：userCode 是客户端可见的用户唯一标识（UUID 编码），userId 是内部数据库自增 ID，不暴露给客户端。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WsHandshakeInterceptor implements HandshakeInterceptor {

    public static final String ATTR_USER_ID = "userId";
    public static final String ATTR_USER_CODE = "userCode";

    private final SysUserMapper sysUserMapper;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        String token = null;
        if (request instanceof ServletServerHttpRequest) {
            token = ((ServletServerHttpRequest) request).getServletRequest().getParameter("token");
        }
        Object loginId = token != null && !token.isEmpty() ? StpUtil.getLoginIdByToken(token) : null;
        if (loginId == null) {
            log.debug("WS handshake rejected: invalid token");
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        Long userId = Long.valueOf(loginId.toString());
        SysUser userDO = sysUserMapper.selectById(userId);
        User user = UserDomainAssembler.toUser(userDO);
        if (user == null || !user.canLogin()) {
            log.debug("WS handshake rejected: user invalid, id={}", userId);
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        attributes.put(ATTR_USER_ID, userId);
        attributes.put(ATTR_USER_CODE, user.getCode());
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        // no-op
    }
}
