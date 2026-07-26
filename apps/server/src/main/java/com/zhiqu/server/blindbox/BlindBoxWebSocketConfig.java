package com.zhiqu.server.blindbox;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
class BlindBoxWebSocketConfig implements WebSocketConfigurer {
    private final BlindBoxWebSocketHandler handler;
    private final String[] allowedOrigins;

    BlindBoxWebSocketConfig(BlindBoxWebSocketHandler handler, @Value("${app.cors.allowed-origins}") String origins) {
        this.handler = handler; this.allowedOrigins = origins.split(",");
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler, "/ws/blind-box").setAllowedOriginPatterns(allowedOrigins);
    }
}
