package com.zhiqu.server.jailbreakgame;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface JailbreakGameRoomRepository extends JpaRepository<JailbreakGameRoomEntity, String> {
    Optional<JailbreakGameRoomEntity> findByCreateRequestId(String requestId);
    boolean existsByInviteCodeAndStatusIn(String inviteCode, Collection<JailbreakGameStatus> statuses);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select r from JailbreakGameRoomEntity r where r.id = :roomId") Optional<JailbreakGameRoomEntity> findLockedById(@Param("roomId") String roomId);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select r from JailbreakGameRoomEntity r where r.inviteCode = :inviteCode") Optional<JailbreakGameRoomEntity> findLockedByInviteCode(@Param("inviteCode") String inviteCode);
    @Query("select r from JailbreakGameRoomEntity r where r.id in (select m.roomId from JailbreakGameMemberEntity m where m.userId = :userId) and r.status in :statuses order by r.createdAt desc") List<JailbreakGameRoomEntity> findActiveForUser(@Param("userId") String userId, @Param("statuses") Collection<JailbreakGameStatus> statuses);
}

interface JailbreakGameMemberRepository extends JpaRepository<JailbreakGameMemberEntity, String> {
    Optional<JailbreakGameMemberEntity> findByRoomIdAndUserId(String roomId, String userId);
    List<JailbreakGameMemberEntity> findByRoomIdOrderByJoinedAtAsc(String roomId);
    long countByRoomId(String roomId);
}

interface JailbreakGameAudioRepository extends JpaRepository<JailbreakGameAudioEntity, String> {
    Optional<JailbreakGameAudioEntity> findByUploadRequestId(String requestId);
    List<JailbreakGameAudioEntity> findByRoomIdAndLevelNumberAndRoundNumberOrderByClipIndexAsc(String roomId, int levelNumber, int roundNumber);
    List<JailbreakGameAudioEntity> findByRoomIdAndLevelNumber(String roomId, int levelNumber);
}

interface JailbreakGameAttemptRepository extends JpaRepository<JailbreakGameAttemptEntity, String> {
    Optional<JailbreakGameAttemptEntity> findByRequestId(String requestId);
    List<JailbreakGameAttemptEntity> findByRoomIdAndLevelNumberOrderByCreatedAtAsc(String roomId, int levelNumber);
}
