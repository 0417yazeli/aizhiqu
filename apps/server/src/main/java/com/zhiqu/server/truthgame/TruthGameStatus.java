package com.zhiqu.server.truthgame;

public enum TruthGameStatus {
    LOBBY,
    QUESTIONING,
    ANSWERING,
    VOTING,
    EVIDENCE_PICK,
    RESULT,
    EXPIRED,
    CANCELLED;

    public boolean isActive() {
        return this == LOBBY || this == QUESTIONING || this == ANSWERING || this == VOTING || this == EVIDENCE_PICK;
    }
}
