package com.zhiqu.server.blindbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "blind_box_tasks")
class BlindBoxTaskEntity {
    static final String SEPARATOR = "\u001F";

    @Id @Column(length = 36) private String id;
    @Column(nullable = false, length = 16) private String source;
    @Column(name = "sketch_url", nullable = false, length = 1000) private String sketchUrl;
    @Column(name = "vague_requirement", nullable = false, length = 500) private String vagueRequirement;
    @Column(name = "hidden_details", nullable = false, columnDefinition = "TEXT") private String hiddenDetails;
    @Column(nullable = false, columnDefinition = "TEXT") private String questions;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected BlindBoxTaskEntity() {}

    BlindBoxTaskEntity(String source, String sketchUrl, String vagueRequirement, String hiddenDetails, List<String> questions) {
        this.id = UUID.randomUUID().toString();
        this.source = source;
        this.sketchUrl = sketchUrl;
        this.vagueRequirement = vagueRequirement;
        this.hiddenDetails = hiddenDetails;
        this.questions = String.join(SEPARATOR, questions);
        this.createdAt = Instant.now();
    }

    String getId() { return id; }
    String getSource() { return source; }
    String getSketchUrl() { return sketchUrl; }
    String getVagueRequirement() { return vagueRequirement; }
    String getHiddenDetails() { return hiddenDetails; }
    List<String> questions() { return questions == null || questions.isBlank() ? List.of() : List.of(questions.split(SEPARATOR, -1)); }
}

@Entity
@Table(name = "blind_box_rooms")
class BlindBoxRoomEntity {
    @Id @Column(length = 36) private String id;
    @Column(name = "boss_user_id", nullable = false, length = 36) private String bossUserId;
    @Column(name = "designer_user_id", length = 36) private String designerUserId;
    @Column(name = "task_id", nullable = false, length = 36) private String taskId;
    @Column(name = "invite_code", nullable = false, length = 6) private String inviteCode;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24) private BlindBoxGameStatus status;
    @Column(name = "asked_question_indexes", columnDefinition = "TEXT") private String askedQuestionIndexes;
    @Column(name = "discovery_history", columnDefinition = "TEXT") private String discoveryHistory;
    @Column(name = "free_question_used", nullable = false) private boolean freeQuestionUsed;
    @Column(name = "audio_media_key", length = 100) private String audioMediaKey;
    @Column(name = "audio_mime_type", length = 100) private String audioMimeType;
    @Column(name = "designer_prompt", columnDefinition = "TEXT") private String designerPrompt;
    @Column(name = "image_media_key", length = 100) private String imageMediaKey;
    @Column(name = "prompt_score") private Integer promptScore;
    @Column(name = "image_score") private Integer imageScore;
    @Column(name = "total_score") private Integer totalScore;
    @Column(name = "judge_comment", length = 500) private String judgeComment;
    @Column(name = "matched_details", columnDefinition = "TEXT") private String matchedDetails;
    @Column(name = "missing_details", columnDefinition = "TEXT") private String missingDetails;
    @Column(name = "judge_error", length = 500) private String judgeError;
    @Column(name = "next_room_id", length = 36) private String nextRoomId;
    @Column(name = "create_request_id", nullable = false, unique = true, length = 36) private String createRequestId;
    @Column(name = "join_request_id", unique = true, length = 36) private String joinRequestId;
    @Column(name = "finish_discovery_request_id", unique = true, length = 36) private String finishDiscoveryRequestId;
    @Column(name = "audio_request_id", unique = true, length = 36) private String audioRequestId;
    @Column(name = "prompt_request_id", unique = true, length = 36) private String promptRequestId;
    @Column(name = "retry_request_id", unique = true, length = 36) private String retryRequestId;
    @Column(name = "swap_request_id", unique = true, length = 36) private String swapRequestId;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Column(name = "completed_at") private Instant completedAt;
    @Version @Column(name = "row_version", nullable = false) private long rowVersion;

    protected BlindBoxRoomEntity() {}

    BlindBoxRoomEntity(String bossUserId, String taskId, String inviteCode, String createRequestId) {
        this.id = UUID.randomUUID().toString();
        this.bossUserId = bossUserId;
        this.taskId = taskId;
        this.inviteCode = inviteCode;
        this.createRequestId = createRequestId;
        this.status = BlindBoxGameStatus.LOBBY;
        this.createdAt = Instant.now();
        this.updatedAt = createdAt;
        this.expiresAt = createdAt.plus(30, ChronoUnit.MINUTES);
    }

    void join(String userId, String requestId) { designerUserId = userId; joinRequestId = requestId; status = BlindBoxGameStatus.DISCOVERY; touch(); }
    void recordQuestion(int index, String question, String answer, boolean free) {
        askedQuestionIndexes = (askedQuestionIndexes == null ? "" : askedQuestionIndexes) + index + ",";
        discoveryHistory = (discoveryHistory == null ? "" : discoveryHistory) + question + BlindBoxTaskEntity.SEPARATOR + answer + BlindBoxTaskEntity.SEPARATOR;
        freeQuestionUsed = freeQuestionUsed || free;
        touch();
    }
    void finishDiscovery(String requestId) { finishDiscoveryRequestId = requestId; status = BlindBoxGameStatus.VOICE_BRIEFING; touch(); }
    void attachAudio(String key, String mime, String requestId) { audioMediaKey = key; audioMimeType = mime; audioRequestId = requestId; status = BlindBoxGameStatus.PROMPT_WRITING; touch(); }
    void submitPrompt(String prompt, String requestId) { designerPrompt = prompt; promptRequestId = requestId; status = BlindBoxGameStatus.IMAGE_GENERATING; judgeError = null; touch(); }
    void setImage(String key) { imageMediaKey = key; status = BlindBoxGameStatus.AI_JUDGING; judgeError = null; touch(); }
    void finishJudge(BlindBoxJudgeResult result) {
        promptScore = result.promptScore(); imageScore = result.imageScore(); totalScore = result.totalScore();
        judgeComment = result.comment(); matchedDetails = String.join(BlindBoxTaskEntity.SEPARATOR, result.matchedDetails());
        missingDetails = String.join(BlindBoxTaskEntity.SEPARATOR, result.missingDetails());
        status = BlindBoxGameStatus.RESULT; completedAt = Instant.now(); judgeError = null; touch();
    }
    void judgeFailed(String error) { status = BlindBoxGameStatus.AI_JUDGING; judgeError = error; touch(); }
    void retry(String requestId) { retryRequestId = requestId; judgeError = null; status = imageMediaKey == null ? BlindBoxGameStatus.IMAGE_GENERATING : BlindBoxGameStatus.AI_JUDGING; touch(); }
    void linkNextRoom(String roomId) { nextRoomId = roomId; touch(); }
    void cancel() { status = BlindBoxGameStatus.CANCELLED; touch(); }
    void expire() { status = BlindBoxGameStatus.EXPIRED; touch(); }
    private void touch() { updatedAt = Instant.now(); }

    String getId() { return id; }
    String getBossUserId() { return bossUserId; }
    String getDesignerUserId() { return designerUserId; }
    String getTaskId() { return taskId; }
    String getInviteCode() { return inviteCode; }
    BlindBoxGameStatus getStatus() { return status; }
    String getAskedQuestionIndexes() { return askedQuestionIndexes; }
    String getDiscoveryHistory() { return discoveryHistory; }
    boolean isFreeQuestionUsed() { return freeQuestionUsed; }
    String getAudioMediaKey() { return audioMediaKey; }
    String getAudioMimeType() { return audioMimeType; }
    String getDesignerPrompt() { return designerPrompt; }
    String getImageMediaKey() { return imageMediaKey; }
    Integer getPromptScore() { return promptScore; }
    Integer getImageScore() { return imageScore; }
    Integer getTotalScore() { return totalScore; }
    String getJudgeComment() { return judgeComment; }
    List<String> matchedDetails() { return split(matchedDetails); }
    List<String> missingDetails() { return split(missingDetails); }
    String getJudgeError() { return judgeError; }
    String getNextRoomId() { return nextRoomId; }
    String getCreateRequestId() { return createRequestId; }
    String getJoinRequestId() { return joinRequestId; }
    String getFinishDiscoveryRequestId() { return finishDiscoveryRequestId; }
    String getAudioRequestId() { return audioRequestId; }
    String getPromptRequestId() { return promptRequestId; }
    String getRetryRequestId() { return retryRequestId; }
    String getSwapRequestId() { return swapRequestId; }
    Instant getExpiresAt() { return expiresAt; }
    Instant getCreatedAt() { return createdAt; }
    Instant getCompletedAt() { return completedAt; }
    long getRowVersion() { return rowVersion; }
    boolean isExpired(Instant now) { return status.isActive() && !expiresAt.isAfter(now); }
    private List<String> split(String value) { return value == null || value.isBlank() ? List.of() : List.of(value.split(BlindBoxTaskEntity.SEPARATOR, -1)); }
}
