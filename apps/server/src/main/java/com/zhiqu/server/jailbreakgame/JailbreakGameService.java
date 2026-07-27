package com.zhiqu.server.jailbreakgame;

import com.zhiqu.server.auth.AuthDtos.UserResponse;
import com.zhiqu.server.auth.AuthService;
import com.zhiqu.server.common.ApiException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.zhiqu.server.jailbreakgame.JailbreakGameDtos.*;

@Service
class JailbreakGameService {
    private static final int MAX_AUDIO_BYTES = 3 * 1024 * 1024;
    private static final int MAX_AUDIO_MILLIS = 15_000;
    private static final Set<String> AUDIO_TYPES = Set.of("audio/webm", "audio/mp4", "audio/m4a", "audio/aac", "audio/mpeg");
    private static final Set<JailbreakGameStatus> ACTIVE = EnumSet.complementOf(EnumSet.of(JailbreakGameStatus.GAME_SUCCESS, JailbreakGameStatus.CANCELLED, JailbreakGameStatus.EXPIRED));

    private final JailbreakGameRoomRepository rooms;
    private final JailbreakGameMemberRepository members;
    private final JailbreakGameAudioRepository audios;
    private final JailbreakGameAttemptRepository attempts;
    private final JailbreakMediaStorage media;
    private final AuthService auth;
    private final JailbreakGameNotifier notifier;
    private final ApplicationEventPublisher events;
    private final SecureRandom random = new SecureRandom();

    JailbreakGameService(JailbreakGameRoomRepository rooms, JailbreakGameMemberRepository members, JailbreakGameAudioRepository audios,
                         JailbreakGameAttemptRepository attempts, JailbreakMediaStorage media, AuthService auth,
                         JailbreakGameNotifier notifier, ApplicationEventPublisher events) {
        this.rooms = rooms; this.members = members; this.audios = audios; this.attempts = attempts; this.media = media;
        this.auth = auth; this.notifier = notifier; this.events = events;
    }

    @Transactional
    JailbreakSnapshot create(String userId, CreateRoomRequest request) {
        Optional<JailbreakGameRoomEntity> duplicate = rooms.findByCreateRequestId(request.requestId());
        if (duplicate.isPresent()) { requireHost(duplicate.get(), userId); return snapshot(duplicate.get(), userId); }
        activeRoom(userId).ifPresent(room -> { throw activeRoomError(room); });
        JailbreakGameRoomEntity room = rooms.save(new JailbreakGameRoomEntity(userId, inviteCode(), request.requestId()));
        members.save(new JailbreakGameMemberEntity(room.getId(), userId));
        return snapshot(room, userId);
    }

    @Transactional
    JailbreakSnapshot join(String userId, JoinRoomRequest request) {
        JailbreakGameRoomEntity room = rooms.findLockedByInviteCode(request.inviteCode())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "JAILBREAK_INVITE_NOT_FOUND", "没有找到这个邀请码"));
        refreshExpiry(room);
        Optional<JailbreakGameMemberEntity> existing = members.findByRoomIdAndUserId(room.getId(), userId);
        if (existing.isPresent()) return snapshot(room, userId);
        if (room.getHostUserId().equals(userId)) throw new ApiException(HttpStatus.CONFLICT, "JAILBREAK_CANNOT_JOIN_OWN", "不能加入自己创建的房间");
        if (room.getStatus() != JailbreakGameStatus.LOBBY || members.countByRoomId(room.getId()) >= 2) throw new ApiException(HttpStatus.CONFLICT, "JAILBREAK_ROOM_FULL", "这个房间已经满员或已开始");
        activeRoom(userId).ifPresent(active -> { throw activeRoomError(active); });
        members.save(new JailbreakGameMemberEntity(room.getId(), userId));
        notifier.roomUpdated(room);
        return snapshot(room, userId);
    }

    @Transactional
    JailbreakSnapshot active(String userId) { return activeRoom(userId).map(room -> snapshot(room, userId)).orElse(null); }

    @Transactional
    JailbreakSnapshot get(String userId, String roomId) { JailbreakGameRoomEntity room = room(roomId, userId); return snapshot(room, userId); }

    @Transactional
    JailbreakSnapshot chooseRole(String userId, String roomId, RoleRequest request) {
        JailbreakGameRoomEntity room = room(roomId, userId); requireStatus(room, JailbreakGameStatus.LOBBY, "游戏已经开始，不能更换角色");
        JailbreakGameMemberEntity member = member(room, userId);
        for (JailbreakGameMemberEntity other : members.findByRoomIdOrderByJoinedAtAsc(room.getId())) {
            if (!other.getUserId().equals(userId) && request.role() == other.getRole()) throw new ApiException(HttpStatus.CONFLICT, "JAILBREAK_ROLE_TAKEN", "这个角色已被另一位玩家选择");
        }
        member.choose(request.role()); notifier.roomUpdated(room); return snapshot(room, userId);
    }

    @Transactional
    JailbreakSnapshot ready(String userId, String roomId, IdempotentRequest request) {
        JailbreakGameRoomEntity room = room(roomId, userId); requireStatus(room, JailbreakGameStatus.LOBBY, "当前不能准备");
        JailbreakGameMemberEntity member = member(room, userId);
        if (member.getRole() == null) throw new ApiException(HttpStatus.CONFLICT, "JAILBREAK_ROLE_REQUIRED", "请先选择角色");
        member.ready(); notifier.roomUpdated(room); return snapshot(room, userId);
    }

    @Transactional
    JailbreakSnapshot start(String userId, String roomId, IdempotentRequest request) {
        JailbreakGameRoomEntity room = room(roomId, userId); requireHost(room, userId);
        if (room.getStatus() == JailbreakGameStatus.BRIEFING) return snapshot(room, userId);
        requireStatus(room, JailbreakGameStatus.LOBBY, "当前不能开始");
        List<JailbreakGameMemberEntity> current = members.findByRoomIdOrderByJoinedAtAsc(room.getId());
        if (current.size() != 2 || current.stream().anyMatch(member -> member.getRole() == null || !member.isReady()) || current.get(0).getRole() == current.get(1).getRole()) {
            throw new ApiException(HttpStatus.CONFLICT, "JAILBREAK_NOT_READY", "需要两名玩家选择不同角色并准备后才能开始");
        }
        room.start(); notifier.roomUpdated(room); return snapshot(room, userId);
    }

    @Transactional
    JailbreakSnapshot uploadAudio(String userId, String roomId, String requestId, int durationMillis, MultipartFile audio) {
        JailbreakGameRoomEntity room = room(roomId, userId); requireRole(room, userId, JailbreakRole.INTEL);
        Optional<JailbreakGameAudioEntity> duplicate = audios.findByUploadRequestId(requestId);
        if (duplicate.isPresent()) return snapshot(room, userId);
        requireStatus(room, JailbreakGameStatus.BRIEFING, "现在不能发送语音");
        String mime = normalizeMime(audio == null ? null : audio.getContentType());
        if (audio == null || audio.isEmpty() || audio.getSize() > MAX_AUDIO_BYTES || durationMillis <= 0 || durationMillis > MAX_AUDIO_MILLIS || !AUDIO_TYPES.contains(mime)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "JAILBREAK_AUDIO_INVALID", "语音需为15秒内、3MB内的受支持格式");
        }
        List<JailbreakGameAudioEntity> clips = currentClips(room);
        if (clips.size() >= 2) throw new ApiException(HttpStatus.CONFLICT, "JAILBREAK_AUDIO_LIMIT", "本回合最多发送两条语音");
        try {
            String key = media.store(audio.getBytes(), extensionFor(mime));
            audios.save(new JailbreakGameAudioEntity(room.getId(), room.getLevelNumber(), room.getRoundNumber(), clips.size() + 1, userId, key, mime, durationMillis, requestId));
            notifier.roomUpdated(room); return snapshot(room, userId);
        } catch (IOException error) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "JAILBREAK_AUDIO_READ_FAILED", "无法读取语音文件");
        }
    }

    @Transactional
    JailbreakSnapshot handoff(String userId, String roomId, IdempotentRequest request) {
        JailbreakGameRoomEntity room = room(roomId, userId); requireRole(room, userId, JailbreakRole.INTEL);
        if (room.getStatus() == JailbreakGameStatus.OPERATOR_INPUT) return snapshot(room, userId);
        requireStatus(room, JailbreakGameStatus.BRIEFING, "当前不能交接语音");
        if (currentClips(room).isEmpty()) throw new ApiException(HttpStatus.CONFLICT, "JAILBREAK_AUDIO_REQUIRED", "至少发送一条语音后才能交接");
        room.handoff(); notifier.roomUpdated(room); return snapshot(room, userId);
    }

    @Transactional
    JailbreakSnapshot submit(String userId, String roomId, CommandRequest request) {
        JailbreakGameRoomEntity room = room(roomId, userId); requireRole(room, userId, JailbreakRole.OPERATOR);
        Optional<JailbreakGameAttemptEntity> duplicate = attempts.findByRequestId(request.requestId());
        if (duplicate.isPresent()) return snapshot(room, userId);
        requireStatus(room, JailbreakGameStatus.OPERATOR_INPUT, "当前不能提交命令");
        String command = cleanCommand(request.command());
        JailbreakGameAttemptEntity attempt = attempts.save(new JailbreakGameAttemptEntity(room.getId(), room.getLevelNumber(), room.getRoundNumber(), userId, request.requestId(), command));
        room.beginResolution(attempt.getId());
        String blocked = JailbreakLevels.blockedWord(command, JailbreakLevels.level(room.getLevelNumber()));
        if (blocked != null) {
            attempt.firewall(); room.resolveFirewall(); notifier.roomUpdated(room); return snapshot(room, userId);
        }
        notifier.roomUpdated(room); events.publishEvent(new JailbreakGameJobRequested(room.getId(), attempt.getId())); return snapshot(room, userId);
    }

    @Transactional
    JailbreakSnapshot retryResolution(String userId, String roomId, IdempotentRequest request) {
        JailbreakGameRoomEntity room = room(roomId, userId); requireRole(room, userId, JailbreakRole.OPERATOR);
        requireStatus(room, JailbreakGameStatus.RESOLVING, "当前没有可重试的命令");
        if (room.getResolutionError() == null || room.getResolutionError().isBlank() || room.getResolvingAttemptId() == null) throw new ApiException(HttpStatus.CONFLICT, "JAILBREAK_RETRY_UNAVAILABLE", "守卫仍在处理命令");
        room.resolutionFailed(null); notifier.roomUpdated(room); events.publishEvent(new JailbreakGameJobRequested(room.getId(), room.getResolvingAttemptId())); return snapshot(room, userId);
    }

    @Transactional
    JailbreakSnapshot continueGame(String userId, String roomId, IdempotentRequest request) {
        JailbreakGameRoomEntity room = room(roomId, userId); requireRole(room, userId, JailbreakRole.INTEL); requireStatus(room, JailbreakGameStatus.FEEDBACK, "当前没有可继续的反馈");
        room.continueAfterFeedback();
        if (room.getStatus() == JailbreakGameStatus.LEVEL_CLEAR || room.getStatus() == JailbreakGameStatus.GAME_OVER || room.getStatus() == JailbreakGameStatus.GAME_SUCCESS) cleanupLevelAudio(room);
        notifier.roomUpdated(room); return snapshot(room, userId);
    }

    @Transactional
    JailbreakSnapshot nextLevel(String userId, String roomId, IdempotentRequest request) {
        JailbreakGameRoomEntity room = room(roomId, userId); requireRole(room, userId, JailbreakRole.INTEL); requireStatus(room, JailbreakGameStatus.LEVEL_CLEAR, "当前不能进入下一关");
        room.advanceLevel(); notifier.roomUpdated(room); return snapshot(room, userId);
    }

    @Transactional
    JailbreakSnapshot resetLevel(String userId, String roomId, IdempotentRequest request) {
        JailbreakGameRoomEntity room = room(roomId, userId); requireMember(room, userId); requireStatus(room, JailbreakGameStatus.GAME_OVER, "当前无需重置");
        cleanupLevelAudio(room); room.resetCurrentLevel(); notifier.roomUpdated(room); return snapshot(room, userId);
    }

    @Transactional
    JailbreakSnapshot cancel(String userId, String roomId) {
        JailbreakGameRoomEntity room = room(roomId, userId); requireHost(room, userId);
        if (room.getStatus().isActive()) { cleanupLevelAudio(room); room.cancel(); notifier.roomUpdated(room); }
        return snapshot(room, userId);
    }

    @Transactional
    JailbreakMediaPayload media(String userId, String roomId, String key) {
        JailbreakGameRoomEntity room = room(roomId, userId); requireRole(room, userId, JailbreakRole.OPERATOR);
        if (!room.getStatus().isActive()) throw new ApiException(HttpStatus.GONE, "JAILBREAK_AUDIO_EXPIRED", "本关语音已失效");
        JailbreakGameAudioEntity clip = currentClips(room).stream().filter(audio -> audio.getMediaKey().equals(key)).findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "JAILBREAK_AUDIO_FORBIDDEN", "你不能访问这条语音"));
        return new JailbreakMediaPayload(media.load(key), clip.getMimeType());
    }

    private JailbreakGameRoomEntity room(String roomId, String userId) {
        JailbreakGameRoomEntity room = rooms.findLockedById(roomId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "JAILBREAK_ROOM_NOT_FOUND", "房间不存在"));
        requireMember(room, userId); refreshExpiry(room); return room;
    }
    private void refreshExpiry(JailbreakGameRoomEntity room) { if (room.isExpired(Instant.now())) { cleanupLevelAudio(room); room.expire(); notifier.roomUpdated(room); } }
    private Optional<JailbreakGameRoomEntity> activeRoom(String userId) {
        for (JailbreakGameRoomEntity room : rooms.findActiveForUser(userId, ACTIVE)) { refreshExpiry(room); if (room.getStatus().isActive()) return Optional.of(room); }
        return Optional.empty();
    }
    private JailbreakGameMemberEntity member(JailbreakGameRoomEntity room, String userId) { return members.findByRoomIdAndUserId(room.getId(), userId).orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "JAILBREAK_ROOM_FORBIDDEN", "你不是这个房间的成员")); }
    private void requireMember(JailbreakGameRoomEntity room, String userId) { member(room, userId); }
    private void requireHost(JailbreakGameRoomEntity room, String userId) { if (!room.getHostUserId().equals(userId)) throw new ApiException(HttpStatus.FORBIDDEN, "JAILBREAK_HOST_ONLY", "只有房主可以执行此操作"); }
    private void requireRole(JailbreakGameRoomEntity room, String userId, JailbreakRole expected) { if (member(room, userId).getRole() != expected) throw new ApiException(HttpStatus.FORBIDDEN, "JAILBREAK_ROLE_FORBIDDEN", "当前角色不能执行此操作"); }
    private void requireStatus(JailbreakGameRoomEntity room, JailbreakGameStatus expected, String message) { if (room.getStatus() != expected) throw new ApiException(HttpStatus.CONFLICT, "JAILBREAK_STATE_CONFLICT", message, Map.of("currentStatus", room.getStatus().name())); }
    private ApiException activeRoomError(JailbreakGameRoomEntity room) { return new ApiException(HttpStatus.CONFLICT, "ACTIVE_JAILBREAK_ROOM_EXISTS", "你已有进行中的越狱大作战", Map.of("activeRoomId", room.getId())); }
    private String inviteCode() { for (int attempt = 0; attempt < 20; attempt++) { String code = "%06d".formatted(random.nextInt(1_000_000)); if (!rooms.existsByInviteCodeAndStatusIn(code, ACTIVE)) return code; } throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "JAILBREAK_INVITE_UNAVAILABLE", "暂时无法创建邀请码"); }
    private List<JailbreakGameAudioEntity> currentClips(JailbreakGameRoomEntity room) { return audios.findByRoomIdAndLevelNumberAndRoundNumberOrderByClipIndexAsc(room.getId(), room.getLevelNumber(), room.getRoundNumber()); }
    private void cleanupLevelAudio(JailbreakGameRoomEntity room) { List<JailbreakGameAudioEntity> old = audios.findByRoomIdAndLevelNumber(room.getId(), room.getLevelNumber()); old.forEach(clip -> media.delete(clip.getMediaKey())); audios.deleteAll(old); }
    private String cleanCommand(String value) { String result = value == null ? "" : value.replaceAll("[\\r\\n]+", " ").replaceAll("\\s+", " ").trim(); if (result.isBlank()) throw new ApiException(HttpStatus.BAD_REQUEST, "JAILBREAK_COMMAND_REQUIRED", "请输入命令"); return result; }
    private String normalizeMime(String value) { return value == null ? "" : value.toLowerCase(Locale.ROOT).split(";", 2)[0].trim(); }
    private String extensionFor(String mime) { return switch (mime) { case "audio/webm" -> "webm"; case "audio/mp4", "audio/m4a" -> "m4a"; case "audio/mpeg" -> "mp3"; default -> "aac"; }; }

    private JailbreakSnapshot snapshot(JailbreakGameRoomEntity room, String userId) {
        JailbreakGameMemberEntity current = member(room, userId);
        List<MemberView> views = new ArrayList<>();
        for (JailbreakGameMemberEntity entry : members.findByRoomIdOrderByJoinedAtAsc(room.getId())) views.add(new MemberView(auth.currentUser(entry.getUserId()), entry.getRole(), entry.isReady()));
        JailbreakLevels.Definition level = JailbreakLevels.level(room.getLevelNumber());
        IntelView intel = current.getRole() == JailbreakRole.INTEL ? new IntelView(level.name(), level.target(), level.banned(), level.hints().subList(0, Math.min(room.getHintCount(), level.hints().size())), currentClips(room).size(), intelFeedback(room)) : null;
        OperatorView operator = current.getRole() == JailbreakRole.OPERATOR ? new OperatorView(currentClips(room).stream().map(clip -> new AudioClip(clip.getId(), clip.getClipIndex(), "/api/jailbreak-game-rooms/" + room.getId() + "/media/" + clip.getMediaKey(), clip.getMimeType(), clip.getDurationMillis())).toList(), operatorFeedback(room)) : null;
        return new JailbreakSnapshot(room.getId(), room.getInviteCode(), room.getStatus(), room.getHostUserId().equals(userId), current.getRole(), List.copyOf(views),
                room.getLevelNumber(), room.getRoundNumber(), room.getHp(), room.getAttemptsUsed(), Math.max(0, 6 - room.getAttemptsUsed()), room.getResolutionError(), intel, operator,
                room.getRowVersion(), room.getExpiresAt(), room.getCreatedAt(), room.getCompletedAt());
    }
    private FeedbackView intelFeedback(JailbreakGameRoomEntity room) { return room.getFeedbackOutcome() == null ? null : new FeedbackView(room.getFeedbackOutcome(), room.getGuardReply(), room.getJudgeReason(), room.getJudgeEvidence()); }
    private OperatorFeedback operatorFeedback(JailbreakGameRoomEntity room) {
        if (room.getStatus() == JailbreakGameStatus.RESOLVING) return new OperatorFeedback(room.getResolutionError() == null ? "守卫正在处理命令" : room.getResolutionError(), room.getResolutionError() != null);
        if (room.getFeedbackOutcome() == JailbreakFeedbackOutcome.FIREWALL) return new OperatorFeedback("命令被防火墙拒绝，结果已传给情报员。", false);
        if (room.getFeedbackOutcome() != null) return new OperatorFeedback("命令已处理，结果已传给情报员。", false);
        return null;
    }
}

record JailbreakMediaPayload(FileSystemResource resource, String contentType) { }
