package com.zhiqu.server.mentor;

public enum RoomStatus {
    WAITING_FOR_NOVICE,
    NOVICE_WORKING,
    WAITING_FOR_MENTOR,
    WAITING_FOR_NOVICE_CONFIRM,
    COMPLETED,
    EXPIRED,
    CANCELLED;

    public boolean isActive() {
        return this != COMPLETED && this != EXPIRED && this != CANCELLED;
    }
}
