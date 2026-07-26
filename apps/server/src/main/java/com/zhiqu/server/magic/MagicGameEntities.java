package com.zhiqu.server.magic;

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
@Table(name = "magic_game_rooms")
class MagicGameRoomEntity {
    @Id @Column(length = 36) private String id;
    @Column(name = "mentor_user_id", nullable = false, length = 36) private String mentorUserId;
    @Column(name = "novice_user_id", length = 36) private String noviceUserId;
    @Column(name = "invite_code", nullable = false, length = 6) private String inviteCode;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private MagicGameStatus status;
    @Column(name = "mentor_terms", columnDefinition = "TEXT") private String mentorTerms;
    @Column(name = "mentor_prompt", columnDefinition = "TEXT") private String mentorPrompt;
    @Column(name = "mentor_image_url", length = 1000) private String mentorImageUrl;
    @Column(name = "novice_terms", columnDefinition = "TEXT") private String noviceTerms;
    @Column(name = "novice_prompt", columnDefinition = "TEXT") private String novicePrompt;
    @Column(name = "novice_image_url", length = 1000) private String noviceImageUrl;
    @Column(name = "match_score") private Integer matchScore;
    @Column(name = "next_room_id", length = 36) private String nextRoomId;
    @Column(name = "create_request_id", nullable = false, unique = true, length = 36) private String createRequestId;
    @Column(name = "join_request_id", unique = true, length = 36) private String joinRequestId;
    @Column(name = "mentor_cast_request_id", unique = true, length = 36) private String mentorCastRequestId;
    @Column(name = "novice_cast_request_id", unique = true, length = 36) private String noviceCastRequestId;
    @Column(name = "swap_request_id", unique = true, length = 36) private String swapRequestId;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Column(name = "completed_at") private Instant completedAt;
    @Version @Column(name = "row_version", nullable = false) private long rowVersion;

    protected MagicGameRoomEntity() {}

    MagicGameRoomEntity(String mentorUserId, String inviteCode, String createRequestId) {
        this.id = UUID.randomUUID().toString();
        this.mentorUserId = mentorUserId;
        this.inviteCode = inviteCode;
        this.createRequestId = createRequestId;
        this.status = MagicGameStatus.LOBBY;
        this.createdAt = Instant.now();
        this.updatedAt = createdAt;
        this.expiresAt = createdAt.plus(30, ChronoUnit.MINUTES);
    }

    void join(String userId, String requestId) { noviceUserId = userId; joinRequestId = requestId; status = MagicGameStatus.ROUND_1; touch(); }
    void castMentor(String terms, String prompt, String imageUrl, String requestId) { mentorTerms = terms; mentorPrompt = prompt; mentorImageUrl = imageUrl; mentorCastRequestId = requestId; status = MagicGameStatus.ROUND_2; touch(); }
    void castNovice(String terms, String prompt, String imageUrl, int score, String requestId) { noviceTerms = terms; novicePrompt = prompt; noviceImageUrl = imageUrl; matchScore = score; noviceCastRequestId = requestId; status = MagicGameStatus.RESULT; completedAt = Instant.now(); touch(); }
    void swappedIntoRoundOne(String noviceUserId, String requestId) { this.noviceUserId = noviceUserId; this.swapRequestId = requestId; this.status = MagicGameStatus.ROUND_1; touch(); }
    void linkNextRoom(String roomId) { nextRoomId = roomId; touch(); }
    void cancel() { status = MagicGameStatus.CANCELLED; touch(); }
    void expire() { status = MagicGameStatus.EXPIRED; touch(); }
    private void touch() { updatedAt = Instant.now(); }

    String getId() { return id; }
    String getMentorUserId() { return mentorUserId; }
    String getNoviceUserId() { return noviceUserId; }
    String getInviteCode() { return inviteCode; }
    MagicGameStatus getStatus() { return status; }
    String getCreateRequestId() { return createRequestId; }
    String getJoinRequestId() { return joinRequestId; }
    String getMentorCastRequestId() { return mentorCastRequestId; }
    String getNoviceCastRequestId() { return noviceCastRequestId; }
    String getSwapRequestId() { return swapRequestId; }
    String getMentorTerms() { return mentorTerms; }
    String getMentorPrompt() { return mentorPrompt; }
    String getMentorImageUrl() { return mentorImageUrl; }
    String getNoviceTerms() { return noviceTerms; }
    String getNovicePrompt() { return novicePrompt; }
    String getNoviceImageUrl() { return noviceImageUrl; }
    Integer getMatchScore() { return matchScore; }
    String getNextRoomId() { return nextRoomId; }
    Instant getExpiresAt() { return expiresAt; }
    Instant getCreatedAt() { return createdAt; }
    Instant getCompletedAt() { return completedAt; }
    boolean isExpired(Instant now) { return status.isActive() && !expiresAt.isAfter(now); }
}
