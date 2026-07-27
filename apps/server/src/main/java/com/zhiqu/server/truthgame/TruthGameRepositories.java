package com.zhiqu.server.truthgame;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface TruthGameRoomRepository extends JpaRepository<TruthGameRoomEntity, String> {
    Optional<TruthGameRoomEntity> findByCreateRequestId(String requestId);
    Optional<TruthGameRoomEntity> findByJoinRequestId(String requestId);
    Optional<TruthGameRoomEntity> findByConstraintRequestId(String requestId);
    Optional<TruthGameRoomEntity> findBySignalRequestId(String requestId);
    Optional<TruthGameRoomEntity> findByPeekRequestId(String requestId);
    Optional<TruthGameRoomEntity> findByMirrorRequestId(String requestId);
    Optional<TruthGameRoomEntity> findByVoteRequestId(String requestId);
    Optional<TruthGameRoomEntity> findByEvidenceRequestId(String requestId);
    Optional<TruthGameRoomEntity> findBySwapRequestId(String requestId);
    boolean existsByInviteCodeAndStatusIn(String inviteCode, Collection<TruthGameStatus> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select room from TruthGameRoomEntity room where room.id = :roomId")
    Optional<TruthGameRoomEntity> findLockedById(@Param("roomId") String roomId);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select room from TruthGameRoomEntity room where room.inviteCode = :inviteCode")
    Optional<TruthGameRoomEntity> findLockedByInviteCode(@Param("inviteCode") String inviteCode);
    @Query("select room from TruthGameRoomEntity room where (room.undercoverUserId = :userId or room.detectiveUserId = :userId) and room.status in :statuses order by room.updatedAt desc")
    List<TruthGameRoomEntity> findActiveForUser(@Param("userId") String userId, @Param("statuses") Collection<TruthGameStatus> statuses);
}

interface TruthGameMessageRepository extends JpaRepository<TruthGameMessageEntity, String> {
    Optional<TruthGameMessageEntity> findByRequestId(String requestId);
    List<TruthGameMessageEntity> findByRoomIdOrderByRoundNumberAscCreatedAtAsc(String roomId);
    List<TruthGameMessageEntity> findByRoomIdAndRoundNumberOrderByCreatedAtAsc(String roomId, int roundNumber);
}
