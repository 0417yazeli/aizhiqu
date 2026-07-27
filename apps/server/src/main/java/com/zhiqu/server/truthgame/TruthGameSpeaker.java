package com.zhiqu.server.truthgame;

public enum TruthGameSpeaker {
    DETECTIVE,
    ONE,
    TWO;

    public static TruthGameSpeaker fromSlot(TruthGameSlot slot) {
        return slot == TruthGameSlot.ONE ? ONE : TWO;
    }

    public TruthGameSlot asSlot() {
        if (this == DETECTIVE) throw new IllegalStateException("侦探消息没有嫌疑人编号");
        return this == ONE ? TruthGameSlot.ONE : TruthGameSlot.TWO;
    }
}
