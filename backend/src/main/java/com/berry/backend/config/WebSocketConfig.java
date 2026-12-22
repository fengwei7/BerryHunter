package com.berry.backend.config;

import com.berry.backend.common.infra.ws.WsHandshakeInterceptor;
import com.berry.backend.modules.game.websocket.GameWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * WebSocket 配置：与 Tomcat 共用 8080 端口
 * <p>
 * 鉴权在通用握手拦截器完成（token 查询参数），SaTokenConfig 已放行 /ws/**；
 * 开发环境经 vite 代理，生产同源，故允许任意 Origin
 */
@Configuration
@EnableWebSocket
@EnableScheduling
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketConfigurer {

    private final GameWebSocketHandler gameWebSocketHandler;
    private final WsHandshakeInterceptor wsHandshakeInterceptor;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(gameWebSocketHandler, "/ws/game")
                .addInterceptors(wsHandshakeInterceptor)
                .setAllowedOrigins("*");
    }
}