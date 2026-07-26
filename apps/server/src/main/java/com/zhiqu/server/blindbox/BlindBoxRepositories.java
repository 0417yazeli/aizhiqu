package com.zhiqu.server.blindbox;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface BlindBoxTaskRepository extends JpaRepository<BlindBoxTaskEntity, String> {
    List<BlindBoxTaskEntity> findBySourceOrderByCreatedAtAsc(String source);
}

interface BlindBoxRoomRepository extends JpaRepository<BlindBoxRoomEntity, String> {
    Optional<BlindBoxRoomEntity> findByCreateRequestId(String requestId);
    Optional<BlindBoxRoomEntity> findByJoinRequestId(String requestId);
    Optional<BlindBoxRoomEntity> findByAudioRequestId(String requestId);
    Optional<BlindBoxRoomEntity> findByPromptRequestId(String requestId);
    Optional<BlindBoxRoomEntity> findByRetryRequestId(String requestId);
    Optional<BlindBoxRoomEntity> findBySwapRequestId(String requestId);
    boolean existsByInviteCodeAndStatusIn(String inviteCode, Collection<BlindBoxGameStatus> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select room from BlindBoxRoomEntity room where room.id = :roomId")
    Optional<BlindBoxRoomEntity> findLockedById(@Param("roomId") String roomId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select room from BlindBoxRoomEntity room where room.inviteCode = :inviteCode")
    Optional<BlindBoxRoomEntity> findLockedByInviteCode(@Param("inviteCode") String inviteCode);

    @Query("select room from BlindBoxRoomEntity room where (room.bossUserId = :userId or room.designerUserId = :userId) and room.status in :statuses order by room.updatedAt desc")
    List<BlindBoxRoomEntity> findActiveForUser(@Param("userId") String userId, @Param("statuses") Collection<BlindBoxGameStatus> statuses);
}
