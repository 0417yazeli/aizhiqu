package com.zhiqu.server.magic;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface MagicGameRoomRepository extends JpaRepository<MagicGameRoomEntity, String> {
    Optional<MagicGameRoomEntity> findByCreateRequestId(String requestId);
    Optional<MagicGameRoomEntity> findByJoinRequestId(String requestId);
    Optional<MagicGameRoomEntity> findByMentorCastRequestId(String requestId);
    Optional<MagicGameRoomEntity> findByNoviceCastRequestId(String requestId);
    Optional<MagicGameRoomEntity> findBySwapRequestId(String requestId);
    boolean existsByInviteCodeAndStatusIn(String inviteCode, Collection<MagicGameStatus> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select room from MagicGameRoomEntity room where room.id = :roomId")
    Optional<MagicGameRoomEntity> findLockedById(@Param("roomId") String roomId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select room from MagicGameRoomEntity room where room.inviteCode = :inviteCode")
    Optional<MagicGameRoomEntity> findLockedByInviteCode(@Param("inviteCode") String inviteCode);

    @Query("select room from MagicGameRoomEntity room where (room.mentorUserId = :userId or room.noviceUserId = :userId) and room.status in :statuses order by room.updatedAt desc")
    List<MagicGameRoomEntity> findActiveForUser(@Param("userId") String userId, @Param("statuses") Collection<MagicGameStatus> statuses);
}
