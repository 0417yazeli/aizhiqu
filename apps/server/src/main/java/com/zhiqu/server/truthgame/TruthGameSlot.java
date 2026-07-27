package com.zhiqu.server.truthgame;

public enum TruthGameSlot {
    ONE,
    TWO;

    public TruthGameSlot other() {
        return this == ONE ? TWO : ONE;
    }
}
