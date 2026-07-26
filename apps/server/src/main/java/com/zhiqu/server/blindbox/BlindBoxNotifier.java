package com.zhiqu.server.blindbox;

import org.springframework.stereotype.Component;

@Component
class BlindBoxNotifier {
    private final BlindBoxWebSocketHandler sockets;

    BlindBoxNotifier(BlindBoxWebSocketHandler sockets) { this.sockets = sockets; }

    void roomUpdated(BlindBoxRoomEntity room) {
        sockets.notifyUser(room.getBossUserId(), room.getId());
        if (room.getDesignerUserId() != null) sockets.notifyUser(room.getDesignerUserId(), room.getId());
    }
}
