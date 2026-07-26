package com.zhiqu.server.blindbox;

import com.zhiqu.server.auth.AuthDtos.UserResponse;
import com.zhiqu.server.auth.AuthService;
import com.zhiqu.server.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.zhiqu.server.blindbox.BlindBoxDtos.*;

@Service
class BlindBoxService {
    private static final Set<BlindBoxGameStatus> ACTIVE = EnumSet.complementOf(EnumSet.of(BlindBoxGameStatus.RESULT, BlindBoxGameStatus.EXPIRED, BlindBoxGameStatus.CANCELLED));
    private static final int MAX_AUDIO_BYTES = 5 * 1024 * 1024;
    private static final Set<String> AUDIO_TYPES = Set.of("audio/webm", "audio/mp4", "audio/m4a", "audio/aac", "audio/mpeg");

    private final BlindBoxRoomRepository rooms;
    private final BlindBoxTaskRepository tasks;
    private final AuthService auth;
    private final QwenClient qwen;
    private final BlindBoxMediaStorage media;
    private final ApplicationEventPublisher events;
    private final BlindBoxNotifier notifier;
    private final SecureRandom random = new SecureRandom();

    BlindBoxService(BlindBoxRoomRepository rooms, BlindBoxTaskRepository tasks, AuthService auth, QwenClient qwen,
                    BlindBoxMediaStorage media, ApplicationEventPublisher events, BlindBoxNotifier notifier) {
        this.rooms = rooms; this.tasks = tasks; this.auth = auth; this.qwen = qwen; this.media = media; this.events = events; this.notifier = notifier;
    }

    @Transactional
    BlindBoxSnapshot create(String userId, CreateRoomRequest request) {
        Optional<BlindBoxRoomEntity> duplicate = rooms.findByCreateRequestId(request.requestId());
        if (duplicate.isPresent()) { requireBoss(duplicate.get(), userId); return snapshot(duplicate.get(), userId); }
        activeRoom(userId).ifPresent(room -> { throw activeRoomError(room); });
        BlindBoxTaskEntity task = taskFor(request.taskMode());
        BlindBoxRoomEntity room = rooms.save(new BlindBoxRoomEntity(userId, task.getId(), generateInviteCode(), request.requestId()));
        return snapshot(room, userId);
    }

    @Transactional
    BlindBoxSnapshot join(String userId, JoinRoomRequest request) {
        Optional<BlindBoxRoomEntity> duplicate = rooms.findByJoinRequestId(request.requestId());
        if (duplicate.isPresent()) { requireDesigner(duplicate.get(), userId); return snapshot(duplicate.get(), userId); }
        BlindBoxRoomEntity room = rooms.findLockedByInviteCode(request.inviteCode())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BLIND_BOX_INVITE_NOT_FOUND", "没有找到这个盲盒邀请码"));
        refreshExpiry(room);
        if (room.getBossUserId().equals(userId)) throw new ApiException(HttpStatus.CONFLICT, "CANNOT_JOIN_OWN_BLIND_BOX", "不能加入自己创建的盲盒房间");
        if (userId.equals(room.getDesignerUserId())) return snapshot(room, userId);
        if (room.getStatus() != BlindBoxGameStatus.LOBBY || room.getDesignerUserId() != null) throw new ApiException(HttpStatus.CONFLICT, "BLIND_BOX_ROOM_FULL", "这个盲盒房间已经有人加入");
        activeRoom(userId).ifPresent(active -> { throw activeRoomError(active); });
        room.join(userId, request.requestId());
        notifier.roomUpdated(room);
        return snapshot(room, userId);
    }

    @Transactional
    BlindBoxSnapshot get(String userId, String roomId) {
        BlindBoxRoomEntity room = requireRoom(roomId, userId);
        refreshExpiry(room);
        return snapshot(room, userId);
    }

    @Transactional
    BlindBoxSnapshot active(String userId) { return activeRoom(userId).map(room -> snapshot(room, userId)).orElse(null); }

    @Transactional
    BlindBoxSnapshot ask(String userId, String roomId, QuestionRequest request) {
        BlindBoxRoomEntity room = requireRoom(roomId, userId);
        requireBoss(room, userId); requireStatus(room, BlindBoxGameStatus.DISCOVERY, "现在不能追问甲方");
        BlindBoxTaskEntity task = task(room);
        boolean free = request.freeQuestion() != null && !request.freeQuestion().isBlank();
        String question;
        int index;
        if (free) {
            if (room.isFreeQuestionUsed()) throw new ApiException(HttpStatus.CONFLICT, "FREE_QUESTION_USED", "本局自由追问已经用过了");
            question = request.freeQuestion().trim(); index = 99;
        } else {
            if (request.questionIndex() == null || request.questionIndex() < 0 || request.questionIndex() >= task.questions().size()) throw new ApiException(HttpStatus.BAD_REQUEST, "QUESTION_INVALID", "请选择有效追问");
            index = request.questionIndex();
            if ((room.getAskedQuestionIndexes() == null ? "" : room.getAskedQuestionIndexes()).contains(index + ",")) throw new ApiException(HttpStatus.CONFLICT, "QUESTION_ALREADY_ASKED", "这个问题已经问过了");
            question = task.questions().get(index);
        }
        String answer;
        try { answer = qwen.answerQuestion(task.getHiddenDetails(), question, history(room)); }
        catch (RuntimeException error) { answer = fallbackAnswer(index); }
        room.recordQuestion(index, question, answer, free);
        notifier.roomUpdated(room);
        return snapshot(room, userId);
    }

    @Transactional
    BlindBoxSnapshot finishDiscovery(String userId, String roomId, FinishDiscoveryRequest request) {
        BlindBoxRoomEntity room = requireRoom(roomId, userId);
        requireBoss(room, userId);
        if (request.requestId().equals(room.getFinishDiscoveryRequestId())) return snapshot(room, userId);
        requireStatus(room, BlindBoxGameStatus.DISCOVERY, "现在不能结束沟通");
        room.finishDiscovery(request.requestId()); notifier.roomUpdated(room); return snapshot(room, userId);
    }

    @Transactional
    BlindBoxSnapshot uploadAudio(String userId, String roomId, String requestId, MultipartFile audio) {
        BlindBoxRoomEntity room = requireRoom(roomId, userId);
        requireBoss(room, userId);
        if (requestId.equals(room.getAudioRequestId())) return snapshot(room, userId);
        requireStatus(room, BlindBoxGameStatus.VOICE_BRIEFING, "现在不能发送录音");
        if (audio == null || audio.isEmpty() || audio.getSize() > MAX_AUDIO_BYTES || !AUDIO_TYPES.contains(normalizeMime(audio.getContentType()))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "AUDIO_INVALID", "录音格式或大小不符合要求");
        }
        try {
            String mime = normalizeMime(audio.getContentType());
            String key = media.store(audio.getBytes(), extensionFor(mime));
            room.attachAudio(key, mime, requestId); notifier.roomUpdated(room); return snapshot(room, userId);
        } catch (IOException exception) { throw new ApiException(HttpStatus.BAD_REQUEST, "AUDIO_READ_FAILED", "无法读取录音文件"); }
    }

    @Transactional
    BlindBoxSnapshot submitPrompt(String userId, String roomId, PromptRequest request) {
        BlindBoxRoomEntity room = requireRoom(roomId, userId);
        requireDesigner(room, userId);
        if (request.requestId().equals(room.getPromptRequestId())) return snapshot(room, userId);
        requireStatus(room, BlindBoxGameStatus.PROMPT_WRITING, "现在不能召唤AI");
        room.submitPrompt(request.prompt().trim(), request.requestId()); notifier.roomUpdated(room); events.publishEvent(new BlindBoxJobRequested(room.getId())); return snapshot(room, userId);
    }

    @Transactional
    BlindBoxSnapshot retryJudge(String userId, String roomId, RetryRequest request) {
        BlindBoxRoomEntity room = requireRoom(roomId, userId);
        if (request.requestId().equals(room.getRetryRequestId())) return snapshot(room, userId);
        requireStatus(room, BlindBoxGameStatus.AI_JUDGING, "当前不需要重新评分");
        room.retry(request.requestId()); notifier.roomUpdated(room); events.publishEvent(new BlindBoxJobRequested(room.getId())); return snapshot(room, userId);
    }

    @Transactional
    BlindBoxSnapshot swap(String userId, String roomId, SwapRequest request) {
        BlindBoxRoomEntity previous = requireRoom(roomId, userId);
        requireStatus(previous, BlindBoxGameStatus.RESULT, "结算后才能互换角色");
        if (previous.getNextRoomId() != null) return snapshot(rooms.findById(previous.getNextRoomId()).orElseThrow(), userId);
        BlindBoxTaskEntity task = taskFor(TaskMode.SEED);
        BlindBoxRoomEntity next = new BlindBoxRoomEntity(previous.getDesignerUserId(), task.getId(), generateInviteCode(), request.requestId());
        next.join(previous.getBossUserId(), request.requestId());
        rooms.save(next); previous.linkNextRoom(next.getId()); notifier.roomUpdated(previous); notifier.roomUpdated(next); return snapshot(next, userId);
    }

    @Transactional
    BlindBoxSnapshot cancel(String userId, String roomId) {
        BlindBoxRoomEntity room = requireRoom(roomId, userId); requireBoss(room, userId); if (room.getStatus().isActive()) room.cancel(); notifier.roomUpdated(room); return snapshot(room, userId);
    }

    @Transactional
    BlindBoxMediaPayload mediaFor(String userId, String roomId, String mediaKey) {
        BlindBoxRoomEntity room = requireRoom(roomId, userId);
        if (!mediaKey.equals(room.getAudioMediaKey()) && !mediaKey.equals(room.getImageMediaKey())) throw new ApiException(HttpStatus.FORBIDDEN, "BLIND_BOX_MEDIA_FORBIDDEN", "你不能访问这个媒体文件");
        String mime = mediaKey.equals(room.getImageMediaKey()) ? "image/jpeg" : room.getAudioMimeType();
        return new BlindBoxMediaPayload(media.load(mediaKey), mime == null || mime.isBlank() ? "application/octet-stream" : mime);
    }

    private BlindBoxTaskEntity taskFor(TaskMode mode) {
        if (mode == TaskMode.AI) {
            try { return tasks.save(qwen.generateTask()); } catch (RuntimeException ignored) { }
        }
        List<BlindBoxTaskEntity> seeds = tasks.findBySourceOrderByCreatedAtAsc("SEED");
        if (seeds.isEmpty()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "BLIND_BOX_TASK_UNAVAILABLE", "任务池暂时不可用");
        return seeds.get(random.nextInt(seeds.size()));
    }
    private BlindBoxTaskEntity task(BlindBoxRoomEntity room) { return tasks.findById(room.getTaskId()).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BLIND_BOX_TASK_NOT_FOUND", "任务不存在")); }
    private BlindBoxRoomEntity requireRoom(String roomId, String userId) {
        BlindBoxRoomEntity room = rooms.findLockedById(roomId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BLIND_BOX_ROOM_NOT_FOUND", "盲盒房间不存在"));
        if (!room.getBossUserId().equals(userId) && !userId.equals(room.getDesignerUserId())) throw new ApiException(HttpStatus.FORBIDDEN, "BLIND_BOX_ROOM_FORBIDDEN", "你不是这个盲盒房间的成员");
        refreshExpiry(room); return room;
    }
    private Optional<BlindBoxRoomEntity> activeRoom(String userId) {
        for (BlindBoxRoomEntity room : rooms.findActiveForUser(userId, ACTIVE)) { refreshExpiry(room); if (room.getStatus().isActive()) return Optional.of(room); }
        return Optional.empty();
    }
    private void refreshExpiry(BlindBoxRoomEntity room) { if (room.isExpired(Instant.now())) { room.expire(); notifier.roomUpdated(room); } }
    private void requireBoss(BlindBoxRoomEntity room, String userId) { if (!room.getBossUserId().equals(userId)) throw new ApiException(HttpStatus.FORBIDDEN, "BLIND_BOX_BOSS_ONLY", "只有老板可以执行此操作"); }
    private void requireDesigner(BlindBoxRoomEntity room, String userId) { if (!userId.equals(room.getDesignerUserId())) throw new ApiException(HttpStatus.FORBIDDEN, "BLIND_BOX_DESIGNER_ONLY", "只有设计师可以执行此操作"); }
    private void requireStatus(BlindBoxRoomEntity room, BlindBoxGameStatus expected, String message) { if (room.getStatus() != expected) throw new ApiException(HttpStatus.CONFLICT, "BLIND_BOX_STATE_CONFLICT", message, Map.of("currentStatus", room.getStatus().name())); }
    private ApiException activeRoomError(BlindBoxRoomEntity room) { return new ApiException(HttpStatus.CONFLICT, "ACTIVE_BLIND_BOX_ROOM_EXISTS", "你已有进行中的盲盒对局", Map.of("activeRoomId", room.getId())); }
    private String generateInviteCode() { for (int attempt = 0; attempt < 20; attempt++) { String code = "%06d".formatted(random.nextInt(1_000_000)); if (!rooms.existsByInviteCodeAndStatusIn(code, ACTIVE)) return code; } throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "BLIND_BOX_INVITE_UNAVAILABLE", "暂时无法创建邀请码"); }
    private List<DiscoveryEntry> history(BlindBoxRoomEntity room) {
        String raw = room.getDiscoveryHistory(); if (raw == null || raw.isBlank()) return List.of();
        String[] parts = raw.split(BlindBoxTaskEntity.SEPARATOR, -1); List<DiscoveryEntry> entries = new ArrayList<>();
        for (int index = 0; index + 1 < parts.length; index += 2) if (!parts[index].isBlank()) entries.add(new DiscoveryEntry(parts[index], parts[index + 1]));
        return List.copyOf(entries);
    }
    private BlindBoxSnapshot snapshot(BlindBoxRoomEntity room, String userId) {
        BlindBoxTaskEntity task = task(room); boolean boss = room.getBossUserId().equals(userId); boolean result = room.getStatus() == BlindBoxGameStatus.RESULT;
        UserResponse bossUser = auth.currentUser(room.getBossUserId()); UserResponse designer = room.getDesignerUserId() == null ? null : auth.currentUser(room.getDesignerUserId());
        TaskView taskView = boss || result ? new TaskView(task.getId(), task.getSource(), task.getSketchUrl(), task.getVagueRequirement(), task.questions()) : null;
        String audioUrl = room.getAudioMediaKey() == null ? null : "/api/blind-box-rooms/" + room.getId() + "/media/" + room.getAudioMediaKey();
        String imageUrl = room.getImageMediaKey() == null ? null : "/api/blind-box-rooms/" + room.getId() + "/media/" + room.getImageMediaKey();
        ScoreView score = new ScoreView(room.getPromptScore(), room.getImageScore(), room.getTotalScore(), room.getJudgeComment(), room.matchedDetails(), room.missingDetails(), room.getJudgeError());
        return new BlindBoxSnapshot(room.getId(), room.getInviteCode(), room.getStatus(), boss ? CurrentUserRole.BOSS : CurrentUserRole.DESIGNER, bossUser, designer,
                taskView, result ? task.getHiddenDetails() : null, boss ? history(room) : List.of(), room.isFreeQuestionUsed(), audioUrl, room.getAudioMimeType(), room.getDesignerPrompt(), imageUrl, score,
                room.getNextRoomId(), room.getRowVersion(), room.getExpiresAt(), room.getCreatedAt(), room.getCompletedAt());
    }
    private String normalizeMime(String value) { return value == null ? "" : value.toLowerCase(java.util.Locale.ROOT).split(";", 2)[0].trim(); }
    private String extensionFor(String mime) { return switch (mime) { case "audio/webm" -> "webm"; case "audio/mp4", "audio/m4a" -> "m4a"; case "audio/mpeg" -> "mp3"; default -> "aac"; }; }
    private String fallbackAnswer(int index) { return switch (index) { case 0 -> "这个主体有一个很明确的身份特征。"; case 1 -> "请注意它身上的关键道具或服装。"; default -> "场景的风格和光线也很重要哦。"; }; }
}

record BlindBoxMediaPayload(org.springframework.core.io.FileSystemResource resource, String contentType) {}
