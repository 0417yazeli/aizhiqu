package com.zhiqu.server.mentor;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface LearningTaskRepository extends JpaRepository<LearningTaskEntity, String> {
    List<LearningTaskEntity> findAllByActiveTrueOrderByTitleAsc();
    Optional<LearningTaskEntity> findByIdAndActiveTrue(String id);
}

interface TaskItemRepository extends JpaRepository<TaskItemEntity, String> {
    List<TaskItemEntity> findAllByTaskIdAndActiveTrueOrderBySortOrderAsc(String taskId);
}

interface MentorRoomRepository extends JpaRepository<MentorRoomEntity, String> {
    Optional<MentorRoomEntity> findByCreateRequestId(String requestId);
    Optional<MentorRoomEntity> findByJoinRequestId(String requestId);
    boolean existsByInviteCodeAndStatusIn(String inviteCode, Collection<RoomStatus> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select room from MentorRoomEntity room where room.id = :roomId")
    Optional<MentorRoomEntity> findLockedById(@Param("roomId") String roomId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select room from MentorRoomEntity room where room.inviteCode = :inviteCode")
    Optional<MentorRoomEntity> findLockedByInviteCode(@Param("inviteCode") String inviteCode);

    @Query("select room from MentorRoomEntity room " +
            "where (room.mentorUserId = :userId or room.noviceUserId = :userId) " +
            "and room.status in :statuses order by room.updatedAt desc")
    List<MentorRoomEntity> findActiveForUser(
            @Param("userId") String userId,
            @Param("statuses") Collection<RoomStatus> statuses
    );
}

interface TaskSubmissionRepository extends JpaRepository<TaskSubmissionEntity, String> {
    Optional<TaskSubmissionEntity> findByRoomId(String roomId);
    Optional<TaskSubmissionEntity> findByRequestId(String requestId);
}

interface MentorReviewRepository extends JpaRepository<MentorReviewEntity, String> {
    Optional<MentorReviewEntity> findByRoomId(String roomId);
    Optional<MentorReviewEntity> findByRequestId(String requestId);
}

interface LearningResultRepository extends JpaRepository<LearningResultEntity, String> {
    Optional<LearningResultEntity> findByRoomId(String roomId);
    Optional<LearningResultEntity> findByRequestId(String requestId);
}
