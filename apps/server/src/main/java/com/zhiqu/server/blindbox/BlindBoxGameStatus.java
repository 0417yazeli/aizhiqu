package com.zhiqu.server.blindbox;

enum BlindBoxGameStatus {
    LOBBY,
    DISCOVERY,
    VOICE_BRIEFING,
    PROMPT_WRITING,
    IMAGE_GENERATING,
    AI_JUDGING,
    RESULT,
    EXPIRED,
    CANCELLED;

    boolean isActive() {
        return this != RESULT && this != EXPIRED && this != CANCELLED;
    }
}
