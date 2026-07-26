package com.zhiqu.server.blindbox;

import com.zhiqu.server.auth.TokenService;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
class BlindBoxWebSocketHandler extends TextWebSocketHandler {
    private static final String USER_ID = "blind-box-user-id";
    private final TokenService tokenService;
    private final ObjectMapper objectMapper;
    private final Map<String, Map<String, WebSocketSession>> sessions = new ConcurrentHashMap<>();

    BlindBoxWebSocketHandler(TokenService tokenService, ObjectMapper objectMapper) { this.tokenService = tokenService; this.objectMapper = objectMapper; }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws IOException {
        JsonNode node = objectMapper.readTree(message.getPayload());
        if (session.getAttributes().get(USER_ID) == null) {
            if (!"AUTH".equals(node.path("type").asText())) { session.close(CloseStatus.POLICY_VIOLATION); return; }
            tokenService.parseUserId(node.path("accessToken").asText()).ifPresentOrElse(userId -> {
                session.getAttributes().put(USER_ID, userId);
                sessions.computeIfAbsent(userId, ignored -> new ConcurrentHashMap<>()).put(session.getId(), session);
                send(session, "{\"type\":\"AUTHENTICATED\"}");
            }, () -> close(session));
            return;
        }
        if ("PING".equals(node.path("type").asText())) send(session, "{\"type\":\"PONG\"}");
    }

    void notifyUser(String userId, String roomId) {
        for (WebSocketSession session : sessions.getOrDefault(userId, Map.of()).values()) {
            if (session.isOpen()) send(session, "{\"type\":\"ROOM_UPDATED\",\"roomId\":\"" + roomId + "\"}");
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Object userId = session.getAttributes().get(USER_ID);
        if (userId instanceof String value) { Map<String, WebSocketSession> userSessions = sessions.get(value); if (userSessions != null) userSessions.remove(session.getId()); }
    }

    private void send(WebSocketSession session, String payload) { try { synchronized (session) { if (session.isOpen()) session.sendMessage(new TextMessage(payload)); } } catch (IOException ignored) { } }
    private void close(WebSocketSession session) { try { session.close(CloseStatus.NOT_ACCEPTABLE); } catch (IOException ignored) { } }
}
