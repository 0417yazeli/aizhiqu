package com.zhiqu.server.jailbreakgame;

/** Published after a command transaction commits, so model work never holds the room lock. */
record JailbreakGameJobRequested(String roomId, String attemptId) { }
