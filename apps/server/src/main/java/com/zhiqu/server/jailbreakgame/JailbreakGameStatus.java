package com.zhiqu.server.jailbreakgame;

public enum JailbreakGameStatus {
    LOBBY, BRIEFING, OPERATOR_INPUT, RESOLVING, FEEDBACK, LEVEL_CLEAR, GAME_OVER, GAME_SUCCESS, CANCELLED, EXPIRED;

    public boolean isActive() {
        return this != GAME_SUCCESS && this != CANCELLED && this != EXPIRED;
    }
}
