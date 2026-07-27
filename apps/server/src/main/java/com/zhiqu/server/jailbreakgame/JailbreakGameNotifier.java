package com.zhiqu.server.jailbreakgame;

import org.springframework.stereotype.Component;

@Component
class JailbreakGameNotifier {
    private final JailbreakGameWebSocketHandler sockets;
    private final JailbreakGameMemberRepository members;
    JailbreakGameNotifier(JailbreakGameWebSocketHandler sockets, JailbreakGameMemberRepository members) { this.sockets = sockets; this.members = members; }
    void roomUpdated(JailbreakGameRoomEntity room) { members.findByRoomIdOrderByJoinedAtAsc(room.getId()).forEach(member -> sockets.notifyUser(member.getUserId(), room.getId())); }
}
