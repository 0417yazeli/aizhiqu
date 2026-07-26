package com.zhiqu.server.mentor;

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
@Table(name = "learning_tasks")
class LearningTaskEntity {
    @Id @Column(length = 36) private String id;
    @Column(nullable = false, unique = true, length = 50) private String slug;
    @Column(nullable = false, length = 80) private String title;
    @Column(nullable = false, length = 500) private String description;
    @Column(nullable = false) private int version;
    @Column(nullable = false) private boolean active;

    protected LearningTaskEntity() {}
    String getId() { return id; }
    String getSlug() { return slug; }
    String getTitle() { return title; }
    String getDescription() { return description; }
}

@Entity
@Table(name = "task_items")
class TaskItemEntity {
    @Id @Column(length = 36) private String id;
    @Column(name = "task_id", nullable = false, length = 36) private String taskId;
    @Column(name = "item_type", nullable = false, length = 30) private String itemType;
    @Column(name = "item_value", nullable = false, length = 200) private String value;
    @Column(name = "sort_order", nullable = false) private int sortOrder;
    @Column(nullable = false) private boolean active;

    protected TaskItemEntity() {}
    String getItemType() { return itemType; }
    String getValue() { return value; }
}

@Entity
@Table(name = "mentor_rooms")
class MentorRoomEntity {
    @Id @Column(length = 36) private String id;
    @Column(name = "task_id", nullable = false, length = 36) private String taskId;
    @Column(name = "mentor_user_id", nullable = false, length = 36) private String mentorUserId;
    @Column(name = "novice_user_id", length = 36) private String noviceUserId;
    @Column(name = "invite_code", nullable = false, length = 6) private String inviteCode;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40) private RoomStatus status;
    @Column(name = "create_request_id", nullable = false, unique = true, length = 36) private String createRequestId;
    @Column(name = "join_request_id", unique = true, length = 36) private String joinRequestId;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Column(name = "completed_at") private Instant completedAt;
    @Version
    @Column(name = "row_version", nullable = false) private long rowVersion;

    protected MentorRoomEntity() {}
    MentorRoomEntity(String taskId, String mentorUserId, String inviteCode, String createRequestId) {
        this.id = UUID.randomUUID().toString();
        this.taskId = taskId;
        this.mentorUserId = mentorUserId;
        this.inviteCode = inviteCode;
        this.createRequestId = createRequestId;
        this.status = RoomStatus.WAITING_FOR_NOVICE;
        this.createdAt = Instant.now();
        this.updatedAt = createdAt;
        this.expiresAt = createdAt.plus(30, ChronoUnit.MINUTES);
    }

    void join(String userId, String requestId) {
        noviceUserId = userId;
        joinRequestId = requestId;
        status = RoomStatus.NOVICE_WORKING;
        touch();
    }
    void markWaitingForMentor() { status = RoomStatus.WAITING_FOR_MENTOR; touch(); }
    void markWaitingForNoviceConfirm() { status = RoomStatus.WAITING_FOR_NOVICE_CONFIRM; touch(); }
    void complete() { status = RoomStatus.COMPLETED; completedAt = Instant.now(); touch(); }
    void cancel() { status = RoomStatus.CANCELLED; touch(); }
    void expire() { status = RoomStatus.EXPIRED; touch(); }
    private void touch() { updatedAt = Instant.now(); }

    String getId() { return id; }
    String getTaskId() { return taskId; }
    String getMentorUserId() { return mentorUserId; }
    String getNoviceUserId() { return noviceUserId; }
    String getInviteCode() { return inviteCode; }
    RoomStatus getStatus() { return status; }
    String getCreateRequestId() { return createRequestId; }
    String getJoinRequestId() { return joinRequestId; }
    Instant getExpiresAt() { return expiresAt; }
    Instant getCreatedAt() { return createdAt; }
    Instant getCompletedAt() { return completedAt; }
    boolean isExpired(Instant now) { return status.isActive() && !expiresAt.isAfter(now); }
}

@Entity
@Table(name = "task_submissions")
class TaskSubmissionEntity {
    @Id @Column(length = 36) private String id;
    @Column(name = "room_id", nullable = false, unique = true, length = 36) private String roomId;
    @Column(name = "novice_user_id", nullable = false, length = 36) private String noviceUserId;
    @Column(name = "request_id", nullable = false, unique = true, length = 36) private String requestId;
    @Column(name = "role_item", nullable = false, length = 200) private String roleItem;
    @Column(name = "scene_item", nullable = false, length = 200) private String sceneItem;
    @Column(name = "tone_item", nullable = false, length = 200) private String toneItem;
    @Column(name = "requirement_item", nullable = false, length = 200) private String requirementItem;
    @Column(name = "prompt_text", nullable = false, columnDefinition = "TEXT") private String promptText;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected TaskSubmissionEntity() {}
    TaskSubmissionEntity(String roomId, String noviceUserId, MentorDtos.SubmissionRequest request) {
        this.id = UUID.randomUUID().toString();
        this.roomId = roomId;
        this.noviceUserId = noviceUserId;
        this.requestId = request.requestId();
        this.roleItem = request.roleItem();
        this.sceneItem = request.sceneItem();
        this.toneItem = request.toneItem();
        this.requirementItem = request.requirementItem();
        this.promptText = request.promptText();
        this.createdAt = Instant.now();
    }
    String getRoomId() { return roomId; }
    String getRoleItem() { return roleItem; }
    String getSceneItem() { return sceneItem; }
    String getToneItem() { return toneItem; }
    String getRequirementItem() { return requirementItem; }
    String getPromptText() { return promptText; }
    Instant getCreatedAt() { return createdAt; }
}

@Entity
@Table(name = "mentor_reviews")
class MentorReviewEntity {
    @Id @Column(length = 36) private String id;
    @Column(name = "room_id", nullable = false, unique = true, length = 36) private String roomId;
    @Column(name = "mentor_user_id", nullable = false, length = 36) private String mentorUserId;
    @Column(name = "request_id", nullable = false, unique = true, length = 36) private String requestId;
    @Column(name = "goal_checked", nullable = false) private boolean goalChecked;
    @Column(name = "context_checked", nullable = false) private boolean contextChecked;
    @Column(name = "format_checked", nullable = false) private boolean formatChecked;
    @Column(name = "constraint_checked", nullable = false) private boolean constraintChecked;
    @Column(nullable = false, length = 1000) private String suggestion;
    @Column(name = "optimized_prompt", nullable = false, columnDefinition = "TEXT") private String optimizedPrompt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected MentorReviewEntity() {}
    MentorReviewEntity(String roomId, String mentorUserId, MentorDtos.ReviewRequest request) {
        this.id = UUID.randomUUID().toString();
        this.roomId = roomId;
        this.mentorUserId = mentorUserId;
        this.requestId = request.requestId();
        this.goalChecked = request.goalChecked();
        this.contextChecked = request.contextChecked();
        this.formatChecked = request.formatChecked();
        this.constraintChecked = request.constraintChecked();
        this.suggestion = request.suggestion();
        this.optimizedPrompt = request.optimizedPrompt();
        this.createdAt = Instant.now();
    }
    String getRoomId() { return roomId; }
    boolean isGoalChecked() { return goalChecked; }
    boolean isContextChecked() { return contextChecked; }
    boolean isFormatChecked() { return formatChecked; }
    boolean isConstraintChecked() { return constraintChecked; }
    String getSuggestion() { return suggestion; }
    String getOptimizedPrompt() { return optimizedPrompt; }
    Instant getCreatedAt() { return createdAt; }
}

@Entity
@Table(name = "learning_results")
class LearningResultEntity {
    @Id @Column(length = 36) private String id;
    @Column(name = "room_id", nullable = false, unique = true, length = 36) private String roomId;
    @Column(name = "request_id", nullable = false, unique = true, length = 36) private String requestId;
    @Column(name = "badge_code", nullable = false, length = 50) private String badgeCode;
    @Column(name = "completed_at", nullable = false) private Instant completedAt;

    protected LearningResultEntity() {}
    LearningResultEntity(String roomId, String requestId) {
        this.id = UUID.randomUUID().toString();
        this.roomId = roomId;
        this.requestId = requestId;
        this.badgeCode = "PROMPT_PARTNERS";
        this.completedAt = Instant.now();
    }
    String getRoomId() { return roomId; }
    String getBadgeCode() { return badgeCode; }
}
