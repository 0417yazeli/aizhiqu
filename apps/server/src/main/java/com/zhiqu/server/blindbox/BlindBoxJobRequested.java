package com.zhiqu.server.blindbox;

/** Published inside the write transaction and consumed only after it commits. */
record BlindBoxJobRequested(String roomId) {}
