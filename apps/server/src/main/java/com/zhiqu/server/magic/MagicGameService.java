package com.zhiqu.server.magic;

import com.zhiqu.server.auth.AuthDtos.UserResponse;
import com.zhiqu.server.auth.AuthService;
import com.zhiqu.server.common.ApiException;
import com.zhiqu.server.mentor.RoomRole;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.zhiqu.server.magic.MagicGameDtos.CastRequest;
import static com.zhiqu.server.magic.MagicGameDtos.CreateRoomRequest;
import static com.zhiqu.server.magic.MagicGameDtos.JoinRoomRequest;
import static com.zhiqu.server.magic.MagicGameDtos.MagicGameSnapshot;
import static com.zhiqu.server.magic.MagicGameDtos.SwapRequest;

@Service
public class MagicGameService {
    private static final Set<MagicGameStatus> ACTIVE_STATUSES = EnumSet.of(MagicGameStatus.LOBBY, MagicGameStatus.ROUND_1, MagicGameStatus.ROUND_2);
    private static final String TERM_SEPARATOR = "\u001F";

    private final MagicGameRoomRepository rooms;
    private final AuthService authService;
    private final SecureRandom random = new SecureRandom();

    public MagicGameService(MagicGameRoomRepository rooms, AuthService authService) {
        this.rooms = rooms;
        this.authService = authService;
    }

    @Transactional
    public MagicGameSnapshot create(String userId, CreateRoomRequest request) {
        Optional<MagicGameRoomEntity> duplicate = rooms.findByCreateRequestId(request.requestId());
        if (duplicate.isPresent()) {
            requireMentor(duplicate.get(), userId);
            return snapshot(duplicate.get(), userId);
        }
        activeRoom(userId).ifPresent(room -> {
            throw activeRoomError(room);
        });
        MagicGameRoomEntity room = rooms.save(new MagicGameRoomEntity(userId, generateInviteCode(), request.requestId()));
        return snapshot(room, userId);
    }

    @Transactional
    public MagicGameSnapshot join(String userId, JoinRoomRequest request) {
        Optional<MagicGameRoomEntity> duplicate = rooms.findByJoinRequestId(request.requestId());
        if (duplicate.isPresent()) {
            requireNovice(duplicate.get(), userId);
            return snapshot(duplicate.get(), userId);
        }
        MagicGameRoomEntity room = rooms.findLockedByInviteCode(request.inviteCode())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MAGIC_INVITE_NOT_FOUND", "没有找到这个魔法邀请码"));
        refreshExpiry(room);
        if (room.getMentorUserId().equals(userId)) {
            throw new ApiException(HttpStatus.CONFLICT, "CANNOT_JOIN_OWN_MAGIC_ROOM", "不能加入自己创建的魔法房间");
        }
        if (userId.equals(room.getNoviceUserId())) return snapshot(room, userId);
        if (room.getStatus() == MagicGameStatus.EXPIRED) {
            throw new ApiException(HttpStatus.CONFLICT, "MAGIC_ROOM_EXPIRED", "魔法邀请码已经过期");
        }
        if (room.getStatus() != MagicGameStatus.LOBBY || room.getNoviceUserId() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "MAGIC_ROOM_FULL", "这个魔法房间已经有人加入");
        }
        activeRoom(userId).ifPresent(active -> {
            throw activeRoomError(active);
        });
        room.join(userId, request.requestId());
        return snapshot(room, userId);
    }

    @Transactional
    public MagicGameSnapshot get(String userId, String roomId) {
        MagicGameRoomEntity room = rooms.findById(roomId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MAGIC_ROOM_NOT_FOUND", "魔法房间不存在"));
        requireMember(room, userId);
        refreshExpiry(room);
        return snapshot(room, userId);
    }

    @Transactional
    public MagicGameSnapshot active(String userId) {
        return activeRoom(userId).map(room -> snapshot(room, userId)).orElse(null);
    }

    @Transactional
    public MagicGameSnapshot castMentor(String userId, String roomId, CastRequest request) {
        Optional<MagicGameRoomEntity> duplicate = rooms.findByMentorCastRequestId(request.requestId());
        if (duplicate.isPresent()) {
            requireMentor(duplicate.get(), userId);
            return snapshot(duplicate.get(), userId);
        }
        MagicGameRoomEntity room = lockedRoom(roomId);
        refreshExpiry(room);
        requireMentor(room, userId);
        requireStatus(room, MagicGameStatus.ROUND_1, "现在还不能施放老手魔法");
        List<String> terms = normalizedTerms(request.terms());
        String prompt = buildPrompt(terms);
        room.castMentor(joinTerms(terms), prompt, imageUrl(room.getId(), prompt), request.requestId());
        return snapshot(room, userId);
    }

    @Transactional
    public MagicGameSnapshot castNovice(String userId, String roomId, CastRequest request) {
        Optional<MagicGameRoomEntity> duplicate = rooms.findByNoviceCastRequestId(request.requestId());
        if (duplicate.isPresent()) {
            requireNovice(duplicate.get(), userId);
            return snapshot(duplicate.get(), userId);
        }
        MagicGameRoomEntity room = lockedRoom(roomId);
        refreshExpiry(room);
        requireNovice(room, userId);
        requireStatus(room, MagicGameStatus.ROUND_2, "现在还不能施放猜词魔法");
        List<String> terms = normalizedTerms(request.terms());
        String prompt = buildPrompt(terms);
        room.castNovice(joinTerms(terms), prompt, imageUrl(room.getId(), prompt), score(splitTerms(room.getMentorTerms()), terms), request.requestId());
        return snapshot(room, userId);
    }

    @Transactional
    public MagicGameSnapshot swap(String userId, String roomId, SwapRequest request) {
        Optional<MagicGameRoomEntity> duplicate = rooms.findBySwapRequestId(request.requestId());
        if (duplicate.isPresent()) {
            requireMember(duplicate.get(), userId);
            return snapshot(duplicate.get(), userId);
        }
        MagicGameRoomEntity previous = lockedRoom(roomId);
        requireMember(previous, userId);
        requireStatus(previous, MagicGameStatus.RESULT, "结算后才能互换角色");
        if (previous.getNextRoomId() != null) {
            MagicGameRoomEntity next = rooms.findById(previous.getNextRoomId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MAGIC_NEXT_ROOM_NOT_FOUND", "下一局魔法房间不存在"));
            return snapshot(next, userId);
        }
        String newMentor = previous.getNoviceUserId();
        String newNovice = previous.getMentorUserId();
        MagicGameRoomEntity next = new MagicGameRoomEntity(newMentor, generateInviteCode(), request.requestId());
        next.swappedIntoRoundOne(newNovice, request.requestId());
        rooms.save(next);
        previous.linkNextRoom(next.getId());
        return snapshot(next, userId);
    }

    @Transactional
    public MagicGameSnapshot cancel(String userId, String roomId) {
        MagicGameRoomEntity room = lockedRoom(roomId);
        requireMentor(room, userId);
        if (room.getStatus().isActive()) room.cancel();
        return snapshot(room, userId);
    }

    private Optional<MagicGameRoomEntity> activeRoom(String userId) {
        for (MagicGameRoomEntity room : rooms.findActiveForUser(userId, ACTIVE_STATUSES)) {
            refreshExpiry(room);
            if (room.getStatus().isActive()) return Optional.of(room);
        }
        return Optional.empty();
    }

    private MagicGameRoomEntity lockedRoom(String roomId) {
        return rooms.findLockedById(roomId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MAGIC_ROOM_NOT_FOUND", "魔法房间不存在"));
    }

    private void refreshExpiry(MagicGameRoomEntity room) {
        if (room.isExpired(Instant.now())) room.expire();
    }

    private ApiException activeRoomError(MagicGameRoomEntity room) {
        return new ApiException(HttpStatus.CONFLICT, "ACTIVE_MAGIC_ROOM_EXISTS", "你已有进行中的魔法对局", Map.of("activeRoomId", room.getId()));
    }

    private void requireMember(MagicGameRoomEntity room, String userId) {
        if (!room.getMentorUserId().equals(userId) && !userId.equals(room.getNoviceUserId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "MAGIC_ROOM_FORBIDDEN", "你不是这个魔法房间的成员");
        }
    }

    private void requireMentor(MagicGameRoomEntity room, String userId) {
        if (!room.getMentorUserId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "MAGIC_MENTOR_ONLY", "只有本局老手可以操作");
        }
    }

    private void requireNovice(MagicGameRoomEntity room, String userId) {
        if (!userId.equals(room.getNoviceUserId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "MAGIC_NOVICE_ONLY", "只有本局新手可以操作");
        }
    }

    private void requireStatus(MagicGameRoomEntity room, MagicGameStatus expected, String message) {
        if (room.getStatus() != expected) {
            throw new ApiException(HttpStatus.CONFLICT, "MAGIC_STATE_CONFLICT", message,
                    Map.of("currentStatus", room.getStatus().name(), "expectedStatus", expected.name()));
        }
    }

    private List<String> normalizedTerms(List<String> rawTerms) {
        if (rawTerms == null || rawTerms.size() != 4) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MAGIC_TERMS_REQUIRED", "请选择4个魔法词条");
        }
        List<String> terms = new ArrayList<>();
        for (String raw : rawTerms) {
            String term = raw == null ? "" : raw.trim();
            if (term.isEmpty() || term.length() > 30 || term.contains(TERM_SEPARATOR)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "MAGIC_TERM_INVALID", "魔法词条格式不正确");
            }
            terms.add(term);
        }
        if (new HashSet<>(terms).size() != terms.size()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MAGIC_TERM_DUPLICATED", "每个魔法词条必须不同");
        }
        return List.copyOf(terms);
    }

    private MagicGameSnapshot snapshot(MagicGameRoomEntity room, String currentUserId) {
        UserResponse mentor = authService.currentUser(room.getMentorUserId());
        UserResponse novice = room.getNoviceUserId() == null ? null : authService.currentUser(room.getNoviceUserId());
        RoomRole role = room.getMentorUserId().equals(currentUserId) ? RoomRole.MENTOR : RoomRole.NOVICE;
        return new MagicGameSnapshot(
                room.getId(), room.getInviteCode(), room.getStatus(), role, mentor, novice,
                splitTerms(room.getMentorTerms()), room.getMentorPrompt(), room.getMentorImageUrl(),
                splitTerms(room.getNoviceTerms()), room.getNovicePrompt(), room.getNoviceImageUrl(), room.getMatchScore(),
                room.getNextRoomId(),
                room.getExpiresAt(), room.getCreatedAt(), room.getCompletedAt()
        );
    }

    private String generateInviteCode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            String code = "%06d".formatted(random.nextInt(1_000_000));
            if (!rooms.existsByInviteCodeAndStatusIn(code, ACTIVE_STATUSES)) return code;
        }
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "MAGIC_INVITE_UNAVAILABLE", "暂时无法创建魔法房间，请重试");
    }

    private String buildPrompt(List<String> terms) {
        return "精美儿童绘本插画，魔法学院场景，" + String.join("，", terms) + "，细腻光影，高细节，无文字";
    }

    private String imageUrl(String roomId, String prompt) {
        int seed = Math.floorMod((roomId + prompt).hashCode(), 1_000_000);
        return "https://image.pollinations.ai/prompt/" + URLEncoder.encode(prompt, StandardCharsets.UTF_8).replace("+", "%20")
                + "?width=768&height=768&nologo=true&seed=" + seed;
    }

    private int score(List<String> mentorTerms, List<String> noviceTerms) {
        if (mentorTerms.isEmpty()) return 35;
        Set<String> original = new HashSet<>(mentorTerms);
        long matches = noviceTerms.stream().filter(original::contains).count();
        return Math.min(95, Math.max(35, 35 + (int) Math.round(matches * 60.0 / original.size())));
    }

    private String joinTerms(List<String> terms) { return String.join(TERM_SEPARATOR, terms); }
    private List<String> splitTerms(String value) { return value == null || value.isBlank() ? List.of() : List.of(value.split(TERM_SEPARATOR, -1)); }
}
