package com.zhiqu.server.truthgame;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(name = "truth_game_rooms")
class TruthGameRoomEntity {
    @Id @Column(length = 36) private String id;
    @Column(name = "undercover_user_id", nullable = false, length = 36) private String undercoverUserId;
    @Column(name = "detective_user_id", length = 36) private String detectiveUserId;
    @Column(name = "invite_code", nullable = false, length = 6) private String inviteCode;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24) private TruthGameStatus status;
    @Column(name = "character_id", length = 40) private String characterId;
    @Enumerated(EnumType.STRING) @Column(name = "human_slot", length = 8) private TruthGameSlot humanSlot;
    @Column(name = "round_number", nullable = false) private int roundNumber;
    @Enumerated(EnumType.STRING) @Column(name = "pending_constraint", length = 24) private TruthConstraint pendingConstraint;
    @Column(name = "signal_pending", nullable = false) private boolean signalPending;
    @Column(name = "mirror_used", nullable = false) private boolean mirrorUsed;
    @Column(name = "signal_used", nullable = false) private boolean signalUsed;
    @Column(name = "peek_used", nullable = false) private boolean peekUsed;
    @Column(name = "reveal_at") private Instant revealAt;
    @Enumerated(EnumType.STRING) @Column(name = "vote_slot", length = 8) private TruthGameSlot voteSlot;
    @Column(name = "evidence_message_id", length = 36) private String evidenceMessageId;
    @Column(name = "create_request_id", nullable = false, unique = true, length = 36) private String createRequestId;
    @Column(name = "join_request_id", unique = true, length = 36) private String joinRequestId;
    @Column(name = "constraint_request_id", unique = true, length = 36) private String constraintRequestId;
    @Column(name = "signal_request_id", unique = true, length = 36) private String signalRequestId;
    @Column(name = "peek_request_id", unique = true, length = 36) private String peekRequestId;
    @Column(name = "mirror_request_id", unique = true, length = 36) private String mirrorRequestId;
    @Column(name = "vote_request_id", unique = true, length = 36) private String voteRequestId;
    @Column(name = "evidence_request_id", unique = true, length = 36) private String evidenceRequestId;
    @Column(name = "swap_request_id", unique = true, length = 36) private String swapRequestId;
    @Column(name = "next_room_id", length = 36) private String nextRoomId;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Column(name = "completed_at") private Instant completedAt;
    @Version @Column(name = "row_version", nullable = false) private long rowVersion;

    protected TruthGameRoomEntity() { }

    TruthGameRoomEntity(String undercoverUserId, String inviteCode, String requestId) {
        this.id = UUID.randomUUID().toString(); this.undercoverUserId = undercoverUserId; this.inviteCode = inviteCode; this.createRequestId = requestId;
        this.status = TruthGameStatus.LOBBY; this.roundNumber = 1; this.createdAt = Instant.now(); this.updatedAt = createdAt; this.expiresAt = createdAt.plus(30, ChronoUnit.MINUTES);
    }

    void join(String userId, String requestId, String characterId, TruthGameSlot humanSlot) { detectiveUserId = userId; joinRequestId = requestId; this.characterId = characterId; this.humanSlot = humanSlot; status = TruthGameStatus.QUESTIONING; touch(); }
    void useConstraint(TruthConstraint value, String requestId) { pendingConstraint = value; constraintRequestId = requestId; touch(); }
    void useSignal(String requestId) { signalPending = true; signalUsed = true; signalRequestId = requestId; touch(); }
    void usePeek(String requestId) { peekUsed = true; peekRequestId = requestId; touch(); }
    void useMirror(String requestId) { mirrorUsed = true; mirrorRequestId = requestId; touch(); }
    void beginAnswering() { status = TruthGameStatus.ANSWERING; touch(); }
    void scheduleReveal(Instant at) { revealAt = at; touch(); }
    void revealRound() { revealAt = null; signalPending = false; pendingConstraint = null; if (roundNumber >= 5) status = TruthGameStatus.VOTING; else { roundNumber++; status = TruthGameStatus.QUESTIONING; } touch(); }
    void vote(TruthGameSlot slot, String requestId) { voteSlot = slot; voteRequestId = requestId; status = TruthGameStatus.EVIDENCE_PICK; touch(); }
    void chooseEvidence(String messageId, String requestId) { evidenceMessageId = messageId; evidenceRequestId = requestId; status = TruthGameStatus.RESULT; completedAt = Instant.now(); touch(); }
    void cancel() { status = TruthGameStatus.CANCELLED; touch(); }
    void expire() { status = TruthGameStatus.EXPIRED; touch(); }
    void linkNextRoom(String id) { nextRoomId = id; touch(); }
    void swappedIntoGame(String detectiveId, String characterId, TruthGameSlot humanSlot, String requestId) { detectiveUserId = detectiveId; this.characterId = characterId; this.humanSlot = humanSlot; swapRequestId = requestId; status = TruthGameStatus.QUESTIONING; touch(); }
    private void touch() { updatedAt = Instant.now(); }

    String getId() { return id; } String getUndercoverUserId() { return undercoverUserId; } String getDetectiveUserId() { return detectiveUserId; }
    String getInviteCode() { return inviteCode; } TruthGameStatus getStatus() { return status; } String getCharacterId() { return characterId; }
    TruthGameSlot getHumanSlot() { return humanSlot; } int getRoundNumber() { return roundNumber; } TruthConstraint getPendingConstraint() { return pendingConstraint; }
    boolean isSignalPending() { return signalPending; } boolean isMirrorUsed() { return mirrorUsed; } boolean isSignalUsed() { return signalUsed; } boolean isPeekUsed() { return peekUsed; }
    Instant getRevealAt() { return revealAt; } TruthGameSlot getVoteSlot() { return voteSlot; } String getEvidenceMessageId() { return evidenceMessageId; }
    String getCreateRequestId() { return createRequestId; } String getJoinRequestId() { return joinRequestId; } String getConstraintRequestId() { return constraintRequestId; }
    String getSignalRequestId() { return signalRequestId; } String getPeekRequestId() { return peekRequestId; } String getMirrorRequestId() { return mirrorRequestId; }
    String getVoteRequestId() { return voteRequestId; } String getEvidenceRequestId() { return evidenceRequestId; } String getSwapRequestId() { return swapRequestId; }
    String getNextRoomId() { return nextRoomId; } Instant getExpiresAt() { return expiresAt; } Instant getCreatedAt() { return createdAt; } Instant getCompletedAt() { return completedAt; }
    boolean isExpired(Instant now) { return status.isActive() && !expiresAt.isAfter(now); }
}

@Entity
@Table(name = "truth_game_messages")
class TruthGameMessageEntity {
    @Id @Column(length = 36) private String id;
    @Column(name = "room_id", nullable = false, length = 36) private String roomId;
    @Column(name = "request_id", unique = true, length = 36) private String requestId;
    @Column(name = "round_number", nullable = false) private int roundNumber;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12) private TruthGameSpeaker speaker;
    @Column(name = "ai_generated", nullable = false) private boolean aiGenerated;
    @Column(name = "body", nullable = false, length = 120) private String body;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "released_at") private Instant releasedAt;

    protected TruthGameMessageEntity() { }
    TruthGameMessageEntity(String roomId, String requestId, int roundNumber, TruthGameSpeaker speaker, boolean aiGenerated, String body, boolean released) {
        this.id = UUID.randomUUID().toString(); this.roomId = roomId; this.requestId = requestId; this.roundNumber = roundNumber; this.speaker = speaker;
        this.aiGenerated = aiGenerated; this.body = body; this.createdAt = Instant.now(); if (released) this.releasedAt = createdAt;
    }
    void release() { if (releasedAt == null) releasedAt = Instant.now(); }
    String getId() { return id; } String getRoomId() { return roomId; } String getRequestId() { return requestId; } int getRoundNumber() { return roundNumber; }
    TruthGameSpeaker getSpeaker() { return speaker; } boolean isAiGenerated() { return aiGenerated; } String getBody() { return body; } Instant getCreatedAt() { return createdAt; } Instant getReleasedAt() { return releasedAt; }
}
