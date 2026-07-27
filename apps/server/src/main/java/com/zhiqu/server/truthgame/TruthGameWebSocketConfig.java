package com.zhiqu.server.truthgame;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
class TruthGameWebSocketConfig implements WebSocketConfigurer {
    private final TruthGameWebSocketHandler handler;
    private final String[] allowedOrigins;
    TruthGameWebSocketConfig(TruthGameWebSocketHandler handler, @Value("${app.cors.allowed-origins}") String origins) { this.handler = handler; allowedOrigins = origins.split(","); }
    @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) { registry.addHandler(handler, "/ws/truth-game").setAllowedOriginPatterns(allowedOrigins); }
}
