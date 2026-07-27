package com.zhiqu.server.truthgame;

import org.springframework.stereotype.Component;

@Component
class TruthGameNotifier {
    private final TruthGameWebSocketHandler sockets;
    TruthGameNotifier(TruthGameWebSocketHandler sockets) { this.sockets = sockets; }
    void roomUpdated(TruthGameRoomEntity room) {
        sockets.notifyUser(room.getUndercoverUserId(), room.getId());
        if (room.getDetectiveUserId() != null) sockets.notifyUser(room.getDetectiveUserId(), room.getId());
    }
}
