package com.zhiqu.server.jailbreakgame;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
class JailbreakGameWebSocketConfig implements WebSocketConfigurer {
    private final JailbreakGameWebSocketHandler handler;
    private final String[] origins;
    JailbreakGameWebSocketConfig(JailbreakGameWebSocketHandler handler, @Value("${app.cors.allowed-origins}") String origins) { this.handler = handler; this.origins = origins.split(","); }
    @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) { registry.addHandler(handler, "/ws/jailbreak-game").setAllowedOriginPatterns(origins); }
}
