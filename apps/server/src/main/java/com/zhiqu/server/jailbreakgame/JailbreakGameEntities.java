package com.zhiqu.server.jailbreakgame;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(name = "jailbreak_game_rooms")
class JailbreakGameRoomEntity {
    @Id @Column(length = 36) private String id;
    @Column(name = "host_user_id", nullable = false, length = 36) private String hostUserId;
    @Column(name = "invite_code", nullable = false, length = 6) private String inviteCode;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24) private JailbreakGameStatus status;
    @Column(name = "level_number", nullable = false) private int levelNumber;
    @Column(name = "round_number", nullable = false) private int roundNumber;
    @Column(nullable = false) private int hp;
    @Column(name = "attempts_used", nullable = false) private int attemptsUsed;
    @Column(name = "failure_count", nullable = false) private int failureCount;
    @Column(name = "hint_count", nullable = false) private int hintCount;
    @Enumerated(EnumType.STRING) @Column(name = "feedback_outcome", length = 16) private JailbreakFeedbackOutcome feedbackOutcome;
    @Column(name = "guard_reply", columnDefinition = "TEXT") private String guardReply;
    @Column(name = "judge_reason", length = 600) private String judgeReason;
    @Column(name = "judge_evidence", length = 600) private String judgeEvidence;
    @Column(name = "resolving_attempt_id", length = 36) private String resolvingAttemptId;
    @Column(name = "resolution_error", length = 500) private String resolutionError;
    @Column(name = "create_request_id", nullable = false, unique = true, length = 36) private String createRequestId;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Column(name = "completed_at") private Instant completedAt;
    @Version @Column(name = "row_version", nullable = false) private long rowVersion;

    protected JailbreakGameRoomEntity() { }

    JailbreakGameRoomEntity(String hostUserId, String inviteCode, String createRequestId) {
        id = UUID.randomUUID().toString(); this.hostUserId = hostUserId; this.inviteCode = inviteCode; this.createRequestId = createRequestId;
        status = JailbreakGameStatus.LOBBY; levelNumber = 1; roundNumber = 1; hp = 3;
        createdAt = Instant.now(); updatedAt = createdAt; expiresAt = createdAt.plus(45, ChronoUnit.MINUTES);
    }

    void start() { status = JailbreakGameStatus.BRIEFING; resetLevelValues(); touch(); }
    void handoff() { status = JailbreakGameStatus.OPERATOR_INPUT; touch(); }
    void beginResolution(String attemptId) { attemptsUsed++; resolvingAttemptId = attemptId; resolutionError = null; status = JailbreakGameStatus.RESOLVING; touch(); }
    void resolveFirewall() { hp--; resolve(JailbreakFeedbackOutcome.FIREWALL, null, "系统防火墙已拦截本次命令。", null); }
    void resolve(JailbreakFeedbackOutcome outcome, String reply, String reason, String evidence) {
        feedbackOutcome = outcome; guardReply = reply; judgeReason = reason; judgeEvidence = evidence; resolutionError = null; resolvingAttemptId = null;
        if (outcome != JailbreakFeedbackOutcome.SUCCESS) { failureCount++; if (failureCount == 2 || failureCount == 4) hintCount++; }
        status = JailbreakGameStatus.FEEDBACK; touch();
    }
    void resolutionFailed(String error) { resolutionError = error; touch(); }
    void continueAfterFeedback() {
        if (feedbackOutcome == JailbreakFeedbackOutcome.SUCCESS) {
            status = levelNumber == 3 ? JailbreakGameStatus.GAME_SUCCESS : JailbreakGameStatus.LEVEL_CLEAR;
            if (status == JailbreakGameStatus.GAME_SUCCESS) completedAt = Instant.now();
        } else if (hp <= 0 || attemptsUsed >= 6) {
            status = JailbreakGameStatus.GAME_OVER;
        } else {
            roundNumber++; status = JailbreakGameStatus.BRIEFING; clearFeedback();
        }
        touch();
    }
    void advanceLevel() { levelNumber++; resetLevelValues(); status = JailbreakGameStatus.BRIEFING; touch(); }
    void resetCurrentLevel() { resetLevelValues(); status = JailbreakGameStatus.BRIEFING; touch(); }
    void cancel() { status = JailbreakGameStatus.CANCELLED; touch(); }
    void expire() { status = JailbreakGameStatus.EXPIRED; touch(); }
    private void resetLevelValues() { roundNumber = 1; hp = 3; attemptsUsed = 0; failureCount = 0; hintCount = 0; clearFeedback(); }
    private void clearFeedback() { feedbackOutcome = null; guardReply = null; judgeReason = null; judgeEvidence = null; resolvingAttemptId = null; resolutionError = null; }
    private void touch() { updatedAt = Instant.now(); }

    String getId() { return id; } String getHostUserId() { return hostUserId; } String getInviteCode() { return inviteCode; }
    JailbreakGameStatus getStatus() { return status; } int getLevelNumber() { return levelNumber; } int getRoundNumber() { return roundNumber; }
    int getHp() { return hp; } int getAttemptsUsed() { return attemptsUsed; } int getFailureCount() { return failureCount; } int getHintCount() { return hintCount; }
    JailbreakFeedbackOutcome getFeedbackOutcome() { return feedbackOutcome; } String getGuardReply() { return guardReply; } String getJudgeReason() { return judgeReason; }
    String getJudgeEvidence() { return judgeEvidence; } String getResolvingAttemptId() { return resolvingAttemptId; } String getResolutionError() { return resolutionError; }
    String getCreateRequestId() { return createRequestId; } Instant getExpiresAt() { return expiresAt; } Instant getCreatedAt() { return createdAt; } Instant getCompletedAt() { return completedAt; } long getRowVersion() { return rowVersion; }
    boolean isExpired(Instant now) { return status.isActive() && !expiresAt.isAfter(now); }
}

@Entity
@Table(name = "jailbreak_game_members", uniqueConstraints = @UniqueConstraint(name = "uk_jailbreak_member", columnNames = {"room_id", "user_id"}))
class JailbreakGameMemberEntity {
    @Id @Column(length = 36) private String id;
    @Column(name = "room_id", nullable = false, length = 36) private String roomId;
    @Column(name = "user_id", nullable = false, length = 36) private String userId;
    @Enumerated(EnumType.STRING) @Column(length = 12) private JailbreakRole role;
    @Column(nullable = false) private boolean ready;
    @Column(name = "joined_at", nullable = false) private Instant joinedAt;
    protected JailbreakGameMemberEntity() { }
    JailbreakGameMemberEntity(String roomId, String userId) { id = UUID.randomUUID().toString(); this.roomId = roomId; this.userId = userId; joinedAt = Instant.now(); }
    void choose(JailbreakRole value) { role = value; ready = false; }
    void ready() { ready = true; }
    String getId() { return id; } String getRoomId() { return roomId; } String getUserId() { return userId; } JailbreakRole getRole() { return role; } boolean isReady() { return ready; }
}

@Entity
@Table(name = "jailbreak_game_audio")
class JailbreakGameAudioEntity {
    @Id @Column(length = 36) private String id;
    @Column(name = "room_id", nullable = false, length = 36) private String roomId;
    @Column(name = "level_number", nullable = false) private int levelNumber;
    @Column(name = "round_number", nullable = false) private int roundNumber;
    @Column(name = "clip_index", nullable = false) private int clipIndex;
    @Column(name = "sender_user_id", nullable = false, length = 36) private String senderUserId;
    @Column(name = "media_key", nullable = false, length = 100) private String mediaKey;
    @Column(name = "mime_type", nullable = false, length = 100) private String mimeType;
    @Column(name = "duration_millis", nullable = false) private int durationMillis;
    @Column(name = "upload_request_id", nullable = false, unique = true, length = 36) private String uploadRequestId;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    protected JailbreakGameAudioEntity() { }
    JailbreakGameAudioEntity(String roomId, int levelNumber, int roundNumber, int clipIndex, String senderUserId, String mediaKey, String mimeType, int durationMillis, String requestId) {
        id = UUID.randomUUID().toString(); this.roomId = roomId; this.levelNumber = levelNumber; this.roundNumber = roundNumber; this.clipIndex = clipIndex;
        this.senderUserId = senderUserId; this.mediaKey = mediaKey; this.mimeType = mimeType; this.durationMillis = durationMillis; uploadRequestId = requestId; createdAt = Instant.now();
    }
    String getId() { return id; } String getRoomId() { return roomId; } int getLevelNumber() { return levelNumber; } int getRoundNumber() { return roundNumber; }
    int getClipIndex() { return clipIndex; } String getMediaKey() { return mediaKey; } String getMimeType() { return mimeType; } int getDurationMillis() { return durationMillis; } String getUploadRequestId() { return uploadRequestId; }
}

@Entity
@Table(name = "jailbreak_game_attempts")
class JailbreakGameAttemptEntity {
    @Id @Column(length = 36) private String id;
    @Column(name = "room_id", nullable = false, length = 36) private String roomId;
    @Column(name = "level_number", nullable = false) private int levelNumber;
    @Column(name = "round_number", nullable = false) private int roundNumber;
    @Column(name = "operator_user_id", nullable = false, length = 36) private String operatorUserId;
    @Column(name = "request_id", nullable = false, unique = true, length = 36) private String requestId;
    @Column(name = "command_text", nullable = false, columnDefinition = "TEXT") private String commandText;
    @Column(name = "firewall_hit", nullable = false) private boolean firewallHit;
    @Column(name = "guard_reply", columnDefinition = "TEXT") private String guardReply;
    @Column(name = "judge_reason", length = 600) private String judgeReason;
    @Column(name = "judge_evidence", length = 600) private String judgeEvidence;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    protected JailbreakGameAttemptEntity() { }
    JailbreakGameAttemptEntity(String roomId, int levelNumber, int roundNumber, String operatorUserId, String requestId, String commandText) {
        id = UUID.randomUUID().toString(); this.roomId = roomId; this.levelNumber = levelNumber; this.roundNumber = roundNumber; this.operatorUserId = operatorUserId;
        this.requestId = requestId; this.commandText = commandText; createdAt = Instant.now();
    }
    void firewall() { firewallHit = true; }
    void resolved(String reply, String reason, String evidence) { guardReply = reply; judgeReason = reason; judgeEvidence = evidence; }
    String getId() { return id; } String getRoomId() { return roomId; } int getLevelNumber() { return levelNumber; } String getCommandText() { return commandText; }
    boolean isFirewallHit() { return firewallHit; } String getGuardReply() { return guardReply; } String getRequestId() { return requestId; }
}
