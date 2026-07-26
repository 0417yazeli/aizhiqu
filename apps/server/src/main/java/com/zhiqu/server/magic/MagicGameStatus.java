package com.zhiqu.server.magic;

public enum MagicGameStatus {
    LOBBY,
    ROUND_1,
    ROUND_2,
    RESULT,
    EXPIRED,
    CANCELLED;

    public boolean isActive() {
        return this == LOBBY || this == ROUND_1 || this == ROUND_2;
    }
}
