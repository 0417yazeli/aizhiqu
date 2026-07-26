package com.zhiqu.server.mentor;

import com.zhiqu.server.auth.AuthDtos.UserResponse;
import com.zhiqu.server.auth.AuthService;
import com.zhiqu.server.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.zhiqu.server.mentor.MentorDtos.ConfirmRequest;
import static com.zhiqu.server.mentor.MentorDtos.CreateRoomRequest;
import static com.zhiqu.server.mentor.MentorDtos.JoinRoomRequest;
import static com.zhiqu.server.mentor.MentorDtos.LearningTaskResponse;
import static com.zhiqu.server.mentor.MentorDtos.ReviewRequest;
import static com.zhiqu.server.mentor.MentorDtos.ReviewResponse;
import static com.zhiqu.server.mentor.MentorDtos.RoomSnapshot;
import static com.zhiqu.server.mentor.MentorDtos.SubmissionRequest;
import static com.zhiqu.server.mentor.MentorDtos.SubmissionResponse;
import static com.zhiqu.server.mentor.MentorDtos.TaskItems;

@Service
public class MentorService {
    private static final Set<RoomStatus> ACTIVE_STATUSES = EnumSet.of(
            RoomStatus.WAITING_FOR_NOVICE,
            RoomStatus.NOVICE_WORKING,
            RoomStatus.WAITING_FOR_MENTOR,
            RoomStatus.WAITING_FOR_NOVICE_CONFIRM
    );

    private final LearningTaskRepository tasks;
    private final TaskItemRepository taskItems;
    private final MentorRoomRepository rooms;
    private final TaskSubmissionRepository submissions;
    private final MentorReviewRepository reviews;
    private final LearningResultRepository results;
    private final AuthService authService;
    private final SecureRandom random = new SecureRandom();

    public MentorService(
            LearningTaskRepository tasks,
            TaskItemRepository taskItems,
            MentorRoomRepository rooms,
            TaskSubmissionRepository submissions,
            MentorReviewRepository reviews,
            LearningResultRepository results,
            AuthService authService
    ) {
        this.tasks = tasks;
        this.taskItems = taskItems;
        this.rooms = rooms;
        this.submissions = submissions;
        this.reviews = reviews;
        this.results = results;
        this.authService = authService;
    }

    @Transactional(readOnly = true)
    public List<LearningTaskResponse> listTasks() {
        return tasks.findAllByActiveTrueOrderByTitleAsc().stream().map(task -> {
            List<TaskItemEntity> items = taskItems.findAllByTaskIdAndActiveTrueOrderBySortOrderAsc(task.getId());
            return new LearningTaskResponse(
                    task.getId(), task.getSlug(), task.getTitle(), task.getDescription(),
                    new TaskItems(
                            values(items, "ROLE"),
                            values(items, "SCENE"),
                            values(items, "TONE"),
                            values(items, "REQUIREMENT"),
                            values(items, "CHECK_ITEM")
                    )
            );
        }).toList();
    }

    @Transactional
    public RoomSnapshot create(String userId, CreateRoomRequest request) {
        Optional<MentorRoomEntity> duplicate = rooms.findByCreateRequestId(request.requestId());
        if (duplicate.isPresent()) {
            requireMentor(duplicate.get(), userId);
            return snapshot(duplicate.get(), userId);
        }
        Optional<MentorRoomEntity> active = activeRoomEntity(userId);
        if (active.isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "ACTIVE_ROOM_EXISTS", "你已有进行中的师徒任务",
                    Map.of("activeRoomId", active.get().getId()));
        }
        LearningTaskEntity task = tasks.findByIdAndActiveTrue(request.taskId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TASK_NOT_FOUND", "这个关卡暂时不可用"));
        MentorRoomEntity room = rooms.save(new MentorRoomEntity(
                task.getId(), userId, generateInviteCode(), request.requestId()
        ));
        return snapshot(room, userId);
    }

    @Transactional
    public RoomSnapshot join(String userId, JoinRoomRequest request) {
        Optional<MentorRoomEntity> duplicate = rooms.findByJoinRequestId(request.requestId());
        if (duplicate.isPresent()) {
            requireNovice(duplicate.get(), userId);
            return snapshot(duplicate.get(), userId);
        }
        MentorRoomEntity room = rooms.findLockedByInviteCode(request.inviteCode())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INVITE_CODE_NOT_FOUND", "没有找到这个邀请码"));
        refreshExpiry(room);
        if (room.getMentorUserId().equals(userId)) {
            throw new ApiException(HttpStatus.CONFLICT, "CANNOT_JOIN_OWN_ROOM", "不能加入自己创建的房间");
        }
        if (userId.equals(room.getNoviceUserId())) return snapshot(room, userId);
        if (room.getStatus() == RoomStatus.EXPIRED) {
            throw new ApiException(HttpStatus.CONFLICT, "ROOM_EXPIRED", "邀请码已经过期");
        }
        if (room.getStatus() != RoomStatus.WAITING_FOR_NOVICE || room.getNoviceUserId() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "ROOM_FULL", "这个房间已经有人加入");
        }
        Optional<MentorRoomEntity> active = activeRoomEntity(userId);
        if (active.isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "ACTIVE_ROOM_EXISTS", "你已有进行中的师徒任务",
                    Map.of("activeRoomId", active.get().getId()));
        }
        room.join(userId, request.requestId());
        return snapshot(room, userId);
    }

    @Transactional
    public RoomSnapshot get(String userId, String roomId) {
        MentorRoomEntity room = rooms.findById(roomId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ROOM_NOT_FOUND", "房间不存在"));
        requireMember(room, userId);
        refreshExpiry(room);
        return snapshot(room, userId);
    }

    @Transactional
    public RoomSnapshot active(String userId) {
        return activeRoomEntity(userId).map(room -> snapshot(room, userId)).orElse(null);
    }

    @Transactional
    public RoomSnapshot submit(String userId, String roomId, SubmissionRequest request) {
        Optional<TaskSubmissionEntity> duplicate = submissions.findByRequestId(request.requestId());
        if (duplicate.isPresent()) {
            MentorRoomEntity room = requireLockedRoom(duplicate.get().getRoomId());
            requireNovice(room, userId);
            return snapshot(room, userId);
        }
        MentorRoomEntity room = requireLockedRoom(roomId);
        refreshExpiry(room);
        requireNovice(room, userId);
        requireStatus(room, RoomStatus.NOVICE_WORKING, "现在不能提交新手答案");
        if (submissions.findByRoomId(roomId).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "SUBMISSION_EXISTS", "这个任务已经提交");
        }
        submissions.save(new TaskSubmissionEntity(roomId, userId, request));
        room.markWaitingForMentor();
        return snapshot(room, userId);
    }

    @Transactional
    public RoomSnapshot review(String userId, String roomId, ReviewRequest request) {
        if (!request.hasAnyCheck()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CHECK_ITEM_REQUIRED", "请至少选择一个检查项");
        }
        Optional<MentorReviewEntity> duplicate = reviews.findByRequestId(request.requestId());
        if (duplicate.isPresent()) {
            MentorRoomEntity room = requireLockedRoom(duplicate.get().getRoomId());
            requireMentor(room, userId);
            return snapshot(room, userId);
        }
        MentorRoomEntity room = requireLockedRoom(roomId);
        refreshExpiry(room);
        requireMentor(room, userId);
        requireStatus(room, RoomStatus.WAITING_FOR_MENTOR, "现在还不能提交指导");
        if (submissions.findByRoomId(roomId).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "SUBMISSION_MISSING", "新手还没有提交答案");
        }
        reviews.save(new MentorReviewEntity(roomId, userId, request));
        room.markWaitingForNoviceConfirm();
        return snapshot(room, userId);
    }

    @Transactional
    public RoomSnapshot confirm(String userId, String roomId, ConfirmRequest request) {
        Optional<LearningResultEntity> duplicate = results.findByRequestId(request.requestId());
        if (duplicate.isPresent()) {
            MentorRoomEntity room = requireLockedRoom(duplicate.get().getRoomId());
            requireNovice(room, userId);
            return snapshot(room, userId);
        }
        MentorRoomEntity room = requireLockedRoom(roomId);
        refreshExpiry(room);
        requireNovice(room, userId);
        requireStatus(room, RoomStatus.WAITING_FOR_NOVICE_CONFIRM, "现在还不能确认完成");
        if (reviews.findByRoomId(roomId).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "REVIEW_MISSING", "老手还没有完成指导");
        }
        results.save(new LearningResultEntity(roomId, request.requestId()));
        room.complete();
        return snapshot(room, userId);
    }

    @Transactional
    public RoomSnapshot cancel(String userId, String roomId) {
        MentorRoomEntity room = requireLockedRoom(roomId);
        requireMentor(room, userId);
        if (room.getStatus().isActive()) room.cancel();
        return snapshot(room, userId);
    }

    private Optional<MentorRoomEntity> activeRoomEntity(String userId) {
        List<MentorRoomEntity> candidates = rooms.findActiveForUser(userId, ACTIVE_STATUSES);
        for (MentorRoomEntity room : candidates) {
            refreshExpiry(room);
            if (room.getStatus().isActive()) return Optional.of(room);
        }
        return Optional.empty();
    }

    private MentorRoomEntity requireLockedRoom(String roomId) {
        return rooms.findLockedById(roomId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ROOM_NOT_FOUND", "房间不存在"));
    }

    private void refreshExpiry(MentorRoomEntity room) {
        if (room.isExpired(Instant.now())) room.expire();
    }

    private void requireMember(MentorRoomEntity room, String userId) {
        if (!room.getMentorUserId().equals(userId) && !userId.equals(room.getNoviceUserId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ROOM_FORBIDDEN", "你不是这个房间的成员");
        }
    }

    private void requireMentor(MentorRoomEntity room, String userId) {
        if (!room.getMentorUserId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "MENTOR_ONLY", "只有本房间老手可以操作");
        }
    }

    private void requireNovice(MentorRoomEntity room, String userId) {
        if (!userId.equals(room.getNoviceUserId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOVICE_ONLY", "只有本房间新手可以操作");
        }
    }

    private void requireStatus(MentorRoomEntity room, RoomStatus expected, String message) {
        if (room.getStatus() != expected) {
            throw new ApiException(HttpStatus.CONFLICT, "ROOM_STATE_CONFLICT", message,
                    Map.of("currentStatus", room.getStatus().name(), "expectedStatus", expected.name()));
        }
    }

    private RoomSnapshot snapshot(MentorRoomEntity room, String currentUserId) {
        LearningTaskEntity task = tasks.findById(room.getTaskId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TASK_NOT_FOUND", "关卡不存在"));
        UserResponse mentor = authService.currentUser(room.getMentorUserId());
        UserResponse novice = room.getNoviceUserId() == null ? null : authService.currentUser(room.getNoviceUserId());
        SubmissionResponse submission = submissions.findByRoomId(room.getId()).map(item -> new SubmissionResponse(
                item.getRoleItem(), item.getSceneItem(), item.getToneItem(), item.getRequirementItem(),
                item.getPromptText(), item.getCreatedAt()
        )).orElse(null);
        ReviewResponse review = reviews.findByRoomId(room.getId()).map(item -> new ReviewResponse(
                item.isGoalChecked(), item.isContextChecked(), item.isFormatChecked(), item.isConstraintChecked(),
                item.getSuggestion(), item.getOptimizedPrompt(), item.getCreatedAt()
        )).orElse(null);
        String badgeCode = results.findByRoomId(room.getId()).map(LearningResultEntity::getBadgeCode).orElse(null);
        RoomRole role = room.getMentorUserId().equals(currentUserId) ? RoomRole.MENTOR : RoomRole.NOVICE;
        return new RoomSnapshot(
                room.getId(), room.getTaskId(), task.getTitle(), room.getInviteCode(), room.getStatus(), role,
                mentor, novice, submission, review, badgeCode, room.getExpiresAt(), room.getCreatedAt(), room.getCompletedAt()
        );
    }

    private List<String> values(List<TaskItemEntity> items, String type) {
        return items.stream().filter(item -> type.equals(item.getItemType())).map(TaskItemEntity::getValue).toList();
    }

    private String generateInviteCode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            String code = "%06d".formatted(random.nextInt(1_000_000));
            if (!rooms.existsByInviteCodeAndStatusIn(code, ACTIVE_STATUSES)) return code;
        }
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "INVITE_CODE_UNAVAILABLE", "暂时无法创建邀请码，请重试");
    }
}
