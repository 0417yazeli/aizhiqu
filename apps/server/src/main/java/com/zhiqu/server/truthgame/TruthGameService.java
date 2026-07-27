package com.zhiqu.server.truthgame;

import com.zhiqu.server.auth.AuthDtos.UserResponse;
import com.zhiqu.server.auth.AuthService;
import com.zhiqu.server.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.zhiqu.server.truthgame.TruthGameDtos.*;

@Service
public class TruthGameService {
    private static final Set<TruthGameStatus> ACTIVE_STATUSES = EnumSet.of(TruthGameStatus.LOBBY, TruthGameStatus.QUESTIONING, TruthGameStatus.ANSWERING, TruthGameStatus.VOTING, TruthGameStatus.EVIDENCE_PICK);
    private final TruthGameRoomRepository rooms;
    private final TruthGameMessageRepository messages;
    private final AuthService authService;
    private final TruthDeepSeekClient deepSeek;
    private final TruthGameNotifier notifier;
    private final SecureRandom random = new SecureRandom();

    public TruthGameService(TruthGameRoomRepository rooms, TruthGameMessageRepository messages, AuthService authService, TruthDeepSeekClient deepSeek, TruthGameNotifier notifier) {
        this.rooms = rooms; this.messages = messages; this.authService = authService; this.deepSeek = deepSeek; this.notifier = notifier;
    }

    @Transactional
    public TruthGameSnapshot create(String userId, CreateRoomRequest request) {
        Optional<TruthGameRoomEntity> duplicate = rooms.findByCreateRequestId(request.requestId());
        if (duplicate.isPresent()) { requireUndercover(duplicate.get(), userId); return snapshot(duplicate.get(), userId); }
        activeRoom(userId).ifPresent(room -> { throw activeRoomError(room); });
        TruthGameRoomEntity room = rooms.save(new TruthGameRoomEntity(userId, inviteCode(), request.requestId()));
        return snapshot(room, userId);
    }

    @Transactional
    public TruthGameSnapshot join(String userId, JoinRoomRequest request) {
        Optional<TruthGameRoomEntity> duplicate = rooms.findByJoinRequestId(request.requestId());
        if (duplicate.isPresent()) { requireDetective(duplicate.get(), userId); return snapshot(duplicate.get(), userId); }
        TruthGameRoomEntity room = rooms.findLockedByInviteCode(request.inviteCode()).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TRUTH_INVITE_NOT_FOUND", "没有找到这个探案邀请码"));
        refresh(room);
        if (room.getUndercoverUserId().equals(userId)) throw new ApiException(HttpStatus.CONFLICT, "CANNOT_JOIN_OWN_TRUTH_ROOM", "不能加入自己创建的探案房间");
        if (userId.equals(room.getDetectiveUserId())) return snapshot(room, userId);
        if (room.getStatus() == TruthGameStatus.EXPIRED) throw new ApiException(HttpStatus.CONFLICT, "TRUTH_ROOM_EXPIRED", "探案邀请码已经过期");
        if (room.getStatus() != TruthGameStatus.LOBBY || room.getDetectiveUserId() != null) throw new ApiException(HttpStatus.CONFLICT, "TRUTH_ROOM_FULL", "这个探案房间已经有人加入");
        activeRoom(userId).ifPresent(active -> { throw activeRoomError(active); });
        room.join(userId, request.requestId(), TruthCharacters.random(random).id(), random.nextBoolean() ? TruthGameSlot.ONE : TruthGameSlot.TWO);
        notifier.roomUpdated(room);
        return snapshot(room, userId);
    }

    @Transactional
    public TruthGameSnapshot get(String userId, String roomId) {
        TruthGameRoomEntity room = lockedRoom(roomId); requireMember(room, userId);
        if (refresh(room)) notifier.roomUpdated(room);
        return snapshot(room, userId);
    }

    @Transactional
    public TruthGameSnapshot active(String userId) {
        Optional<TruthGameRoomEntity> room = activeRoom(userId);
        return room.map(value -> snapshot(value, userId)).orElse(null);
    }

    @Transactional
    public TruthGameSnapshot useConstraint(String userId, String roomId, ConstraintRequest request) {
        Optional<TruthGameRoomEntity> duplicate = rooms.findByConstraintRequestId(request.requestId());
        if (duplicate.isPresent()) { requireDetective(duplicate.get(), userId); return snapshot(duplicate.get(), userId); }
        TruthGameRoomEntity room = readyRoom(roomId); requireDetective(room, userId); requireStatus(room, TruthGameStatus.QUESTIONING, "下一轮提问前才能使用紧箍咒");
        if (room.getPendingConstraint() != null) throw new ApiException(HttpStatus.CONFLICT, "TRUTH_CONSTRAINT_USED", "本局紧箍咒已经准备好了");
        if (room.getConstraintRequestId() != null) throw new ApiException(HttpStatus.CONFLICT, "TRUTH_CONSTRAINT_USED", "每局只能使用一次紧箍咒");
        room.useConstraint(request.constraint(), request.requestId()); notifier.roomUpdated(room); return snapshot(room, userId);
    }

    @Transactional
    public TruthGameSnapshot useSignal(String userId, String roomId, ActionRequest request) {
        Optional<TruthGameRoomEntity> duplicate = rooms.findBySignalRequestId(request.requestId());
        if (duplicate.isPresent()) { requireUndercover(duplicate.get(), userId); return snapshot(duplicate.get(), userId); }
        TruthGameRoomEntity room = readyRoom(roomId); requireUndercover(room, userId); requireStatus(room, TruthGameStatus.QUESTIONING, "侦探提问前才能安排信号干扰");
        if (room.isSignalUsed()) throw new ApiException(HttpStatus.CONFLICT, "TRUTH_SIGNAL_USED", "每局只能使用一次信号干扰");
        room.useSignal(request.requestId()); notifier.roomUpdated(room); return snapshot(room, userId);
    }

    @Transactional
    public TruthGameSnapshot ask(String userId, String roomId, TextRequest request) {
        Optional<TruthGameMessageEntity> duplicate = messages.findByRequestId(request.requestId());
        if (duplicate.isPresent()) { TruthGameRoomEntity oldRoom = lockedRoom(duplicate.get().getRoomId()); requireDetective(oldRoom, userId); return snapshot(oldRoom, userId); }
        TruthGameRoomEntity room = readyRoom(roomId); requireDetective(room, userId); requireStatus(room, TruthGameStatus.QUESTIONING, "现在还不能继续提问");
        String question = clean(request.text(), 80);
        TruthCharacters.CharacterCard character = character(room);
        List<TruthGameMessageEntity> history = messages.findByRoomIdOrderByRoundNumberAscCreatedAtAsc(room.getId());
        room.beginAnswering();
        messages.save(new TruthGameMessageEntity(room.getId(), request.requestId(), room.getRoundNumber(), TruthGameSpeaker.DETECTIVE, false, question, true));
        String aiReply = deepSeek.reply(character, history, question, room.getPendingConstraint(), room.isSignalPending());
        messages.save(new TruthGameMessageEntity(room.getId(), null, room.getRoundNumber(), TruthGameSpeaker.fromSlot(room.getHumanSlot().other()), true, aiReply, false));
        notifier.roomUpdated(room);
        return snapshot(room, userId);
    }

    @Transactional
    public TruthGameSnapshot answer(String userId, String roomId, TextRequest request) {
        Optional<TruthGameMessageEntity> duplicate = messages.findByRequestId(request.requestId());
        if (duplicate.isPresent()) { TruthGameRoomEntity oldRoom = lockedRoom(duplicate.get().getRoomId()); requireUndercover(oldRoom, userId); return snapshot(oldRoom, userId); }
        TruthGameRoomEntity room = readyRoom(roomId); requireUndercover(room, userId); requireStatus(room, TruthGameStatus.ANSWERING, "现在请等待侦探提问");
        String answer = validateHumanAnswer(clean(request.text(), 35), character(room), room.getPendingConstraint());
        List<TruthGameMessageEntity> current = messages.findByRoomIdAndRoundNumberOrderByCreatedAtAsc(room.getId(), room.getRoundNumber());
        if (current.stream().noneMatch(message -> message.getSpeaker() == TruthGameSpeaker.DETECTIVE) || current.stream().noneMatch(TruthGameMessageEntity::isAiGenerated)) {
            throw new ApiException(HttpStatus.CONFLICT, "TRUTH_AI_PENDING", "另一名嫌疑人还在整理回答");
        }
        if (current.stream().anyMatch(message -> message.getSpeaker() == TruthGameSpeaker.fromSlot(room.getHumanSlot()))) {
            throw new ApiException(HttpStatus.CONFLICT, "TRUTH_ANSWER_EXISTS", "这一轮已经回答过了");
        }
        messages.save(new TruthGameMessageEntity(room.getId(), request.requestId(), room.getRoundNumber(), TruthGameSpeaker.fromSlot(room.getHumanSlot()), false, answer, false));
        room.scheduleReveal(Instant.now().plusSeconds(2 + random.nextInt(4)));
        notifier.roomUpdated(room);
        return snapshot(room, userId);
    }

    @Transactional
    public PeekResponse peek(String userId, String roomId, ActionRequest request) {
        Optional<TruthGameRoomEntity> duplicate = rooms.findByPeekRequestId(request.requestId());
        if (duplicate.isPresent()) { requireUndercover(duplicate.get(), userId); return new PeekResponse(aiDraft(duplicate.get())); }
        TruthGameRoomEntity room = readyRoom(roomId); requireUndercover(room, userId); requireStatus(room, TruthGameStatus.ANSWERING, "侦探提问后才能偷看剧本");
        if (room.isPeekUsed()) throw new ApiException(HttpStatus.CONFLICT, "TRUTH_PEEK_USED", "每局只能偷看一次剧本");
        room.usePeek(request.requestId()); notifier.roomUpdated(room); return new PeekResponse(aiDraft(room));
    }

    @Transactional
    public MirrorResponse mirror(String userId, String roomId, MirrorRequest request) {
        Optional<TruthGameRoomEntity> duplicate = rooms.findByMirrorRequestId(request.requestId());
        if (duplicate.isPresent()) { requireDetective(duplicate.get(), userId); return new MirrorResponse(request.messageId(), "照妖镜已经用过了，请继续观察整局对话。"); }
        TruthGameRoomEntity room = readyRoom(roomId); requireDetective(room, userId);
        if (room.isMirrorUsed()) throw new ApiException(HttpStatus.CONFLICT, "TRUTH_MIRROR_USED", "每局只能使用一次照妖镜");
        TruthGameMessageEntity message = messages.findById(request.messageId()).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TRUTH_MESSAGE_NOT_FOUND", "这条消息找不到了"));
        if (!room.getId().equals(message.getRoomId()) || message.getReleasedAt() == null || message.getSpeaker() == TruthGameSpeaker.DETECTIVE) throw new ApiException(HttpStatus.CONFLICT, "TRUTH_MIRROR_INVALID", "照妖镜只能查看已公开的嫌疑人回答");
        room.useMirror(request.requestId()); notifier.roomUpdated(room);
        boolean pointsToAi = random.nextInt(10) < 8 ? message.isAiGenerated() : !message.isAiGenerated();
        return new MirrorResponse(message.getId(), pointsToAi ? "照妖镜闪了一下：这条话妖气偏高。" : "照妖镜很平静：这条话妖气偏低。记得它也可能看错。 ");
    }

    @Transactional
    public TruthGameSnapshot vote(String userId, String roomId, SlotRequest request) {
        Optional<TruthGameRoomEntity> duplicate = rooms.findByVoteRequestId(request.requestId());
        if (duplicate.isPresent()) { requireDetective(duplicate.get(), userId); return snapshot(duplicate.get(), userId); }
        TruthGameRoomEntity room = readyRoom(roomId); requireDetective(room, userId); requireStatus(room, TruthGameStatus.VOTING, "五轮结束后才能盖章");
        room.vote(request.slot(), request.requestId()); notifier.roomUpdated(room); return snapshot(room, userId);
    }

    @Transactional
    public TruthGameSnapshot chooseEvidence(String userId, String roomId, EvidenceRequest request) {
        Optional<TruthGameRoomEntity> duplicate = rooms.findByEvidenceRequestId(request.requestId());
        if (duplicate.isPresent()) { requireDetective(duplicate.get(), userId); return snapshot(duplicate.get(), userId); }
        TruthGameRoomEntity room = readyRoom(roomId); requireDetective(room, userId); requireStatus(room, TruthGameStatus.EVIDENCE_PICK, "先完成AI指认，再选择破绽");
        TruthGameMessageEntity message = messages.findById(request.messageId()).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TRUTH_MESSAGE_NOT_FOUND", "这条消息找不到了"));
        if (!room.getId().equals(message.getRoomId()) || message.getReleasedAt() == null || message.getSpeaker() == TruthGameSpeaker.DETECTIVE) throw new ApiException(HttpStatus.CONFLICT, "TRUTH_EVIDENCE_INVALID", "请选择一条已公开的嫌疑人回答");
        room.chooseEvidence(message.getId(), request.requestId()); notifier.roomUpdated(room); return snapshot(room, userId);
    }

    @Transactional
    public TruthGameSnapshot swap(String userId, String roomId, ActionRequest request) {
        Optional<TruthGameRoomEntity> duplicate = rooms.findBySwapRequestId(request.requestId());
        if (duplicate.isPresent()) { requireMember(duplicate.get(), userId); return snapshot(duplicate.get(), userId); }
        TruthGameRoomEntity previous = lockedRoom(roomId); requireMember(previous, userId); requireStatus(previous, TruthGameStatus.RESULT, "结算后才能互换身份");
        if (previous.getNextRoomId() != null) return snapshot(rooms.findById(previous.getNextRoomId()).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TRUTH_NEXT_ROOM_NOT_FOUND", "下一局房间不存在")), userId);
        TruthGameRoomEntity next = new TruthGameRoomEntity(previous.getDetectiveUserId(), inviteCode(), request.requestId());
        next.swappedIntoGame(previous.getUndercoverUserId(), TruthCharacters.random(random).id(), random.nextBoolean() ? TruthGameSlot.ONE : TruthGameSlot.TWO, request.requestId());
        rooms.save(next); previous.linkNextRoom(next.getId()); notifier.roomUpdated(previous); notifier.roomUpdated(next); return snapshot(next, userId);
    }

    @Transactional
    public TruthGameSnapshot cancel(String userId, String roomId) {
        TruthGameRoomEntity room = lockedRoom(roomId); requireUndercover(room, userId); if (room.getStatus().isActive()) room.cancel(); notifier.roomUpdated(room); return snapshot(room, userId);
    }

    private TruthGameRoomEntity readyRoom(String roomId) { TruthGameRoomEntity room = lockedRoom(roomId); if (refresh(room)) notifier.roomUpdated(room); return room; }
    private TruthGameRoomEntity lockedRoom(String roomId) { return rooms.findLockedById(roomId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TRUTH_ROOM_NOT_FOUND", "探案房间不存在")); }
    private boolean refresh(TruthGameRoomEntity room) {
        if (room.isExpired(Instant.now())) { room.expire(); return true; }
        if (room.getStatus() == TruthGameStatus.ANSWERING && room.getRevealAt() != null && !room.getRevealAt().isAfter(Instant.now())) {
            messages.findByRoomIdAndRoundNumberOrderByCreatedAtAsc(room.getId(), room.getRoundNumber()).forEach(message -> { if (message.getSpeaker() != TruthGameSpeaker.DETECTIVE) message.release(); });
            room.revealRound(); return true;
        }
        return false;
    }
    private Optional<TruthGameRoomEntity> activeRoom(String userId) {
        for (TruthGameRoomEntity room : rooms.findActiveForUser(userId, ACTIVE_STATUSES)) { refresh(room); if (room.getStatus().isActive()) return Optional.of(room); }
        return Optional.empty();
    }
    private TruthGameSnapshot snapshot(TruthGameRoomEntity room, String userId) {
        TruthGameRole role = room.getUndercoverUserId().equals(userId) ? TruthGameRole.UNDERCOVER : TruthGameRole.DETECTIVE;
        TruthCharacters.CharacterCard rawCard = room.getCharacterId() == null ? null : character(room);
        CharacterCard card = rawCard == null ? null : new CharacterCard(rawCard.id(), rawCard.name(), rawCard.traits(), rawCard.catchphrase(), rawCard.speakingStyle());
        List<Message> visible = messages.findByRoomIdOrderByRoundNumberAscCreatedAtAsc(room.getId()).stream().filter(message -> message.getReleasedAt() != null).map(message -> new Message(message.getId(), message.getRoundNumber(), message.getSpeaker(), message.getBody(), message.getCreatedAt())).toList();
        TruthGameSlot vote = role == TruthGameRole.DETECTIVE || room.getStatus() == TruthGameStatus.RESULT ? room.getVoteSlot() : null;
        String evidence = room.getStatus() == TruthGameStatus.RESULT ? room.getEvidenceMessageId() : null;
        return new TruthGameSnapshot(room.getId(), room.getInviteCode(), room.getStatus(), role,
                authService.currentUser(room.getUndercoverUserId()), room.getDetectiveUserId() == null ? null : authService.currentUser(room.getDetectiveUserId()),
                card, role == TruthGameRole.UNDERCOVER ? room.getHumanSlot() : null, room.getRoundNumber(), room.getPendingConstraint(), visible,
                room.getStatus() == TruthGameStatus.ANSWERING, tools(room, role), vote, evidence, room.getStatus() == TruthGameStatus.RESULT ? reveal(room) : null,
                room.getNextRoomId(), room.getExpiresAt(), room.getCreatedAt(), room.getCompletedAt());
    }
    private Tools tools(TruthGameRoomEntity room, TruthGameRole role) {
        boolean detective = role == TruthGameRole.DETECTIVE;
        boolean hasSuspectMessage = messages.findByRoomIdOrderByRoundNumberAscCreatedAtAsc(room.getId()).stream().anyMatch(message -> message.getReleasedAt() != null && message.getSpeaker() != TruthGameSpeaker.DETECTIVE);
        return new Tools(detective && !room.isMirrorUsed() && hasSuspectMessage, detective && room.getConstraintRequestId() == null && room.getStatus() == TruthGameStatus.QUESTIONING,
                !detective && !room.isSignalUsed() && room.getStatus() == TruthGameStatus.QUESTIONING, !detective && !room.isPeekUsed() && room.getStatus() == TruthGameStatus.ANSWERING);
    }
    private Reveal reveal(TruthGameRoomEntity room) {
        TruthGameMessageEntity evidence = room.getEvidenceMessageId() == null ? null : messages.findById(room.getEvidenceMessageId()).orElse(null);
        boolean correct = room.getVoteSlot() == room.getHumanSlot().other();
        boolean strongEvidence = evidence != null && evidence.isAiGenerated() && hasMachineCue(evidence.getBody());
        List<String> badges = new ArrayList<>(); if (correct) badges.add("破案成功"); else badges.add("百变卧底"); if (correct && strongEvidence) badges.add("金牌探员");
        String explanation = evidence == null ? "速度和单一措辞都不能证明对方是AI。" : evidenceExplanation(evidence, strongEvidence);
        return new Reveal(room.getHumanSlot().other(), room.getHumanSlot(), correct, explanation, badges);
    }
    private boolean hasMachineCue(String text) { return text.contains("首先") || text.contains("其次") || text.contains("最后") || text.contains("总之") || text.contains("我会认真回答"); }
    private String evidenceExplanation(TruthGameMessageEntity evidence, boolean strongEvidence) {
        if (strongEvidence) return "这条回答带有模板化的总结或分点痕迹，是值得继续追问的线索；但它仍不是AI的绝对证据。";
        return evidence.isAiGenerated() ? "这条确实来自AI，但它没有明显机器味。识别AI更应观察多轮一致性，而不是只看一句话。" : "这条来自真人。礼貌、简短或说话特别像角色，都不能单独证明对方是AI。";
    }
    private String aiDraft(TruthGameRoomEntity room) {
        return messages.findByRoomIdAndRoundNumberOrderByCreatedAtAsc(room.getId(), room.getRoundNumber()).stream().filter(TruthGameMessageEntity::isAiGenerated).findFirst().map(TruthGameMessageEntity::getBody).orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "TRUTH_DRAFT_PENDING", "剧本还在生成，请稍等"));
    }
    private TruthCharacters.CharacterCard character(TruthGameRoomEntity room) { return TruthCharacters.byId(room.getCharacterId()); }
    private String clean(String value, int max) { String result = value == null ? "" : value.replaceAll("[\\r\\n]+", " ").replaceAll("\\s+", " ").trim(); if (result.isBlank()) throw new ApiException(HttpStatus.BAD_REQUEST, "TRUTH_TEXT_REQUIRED", "请输入一句话"); return truncate(result, max); }
    private String validateHumanAnswer(String answer, TruthCharacters.CharacterCard card, TruthConstraint constraint) {
        if (constraint == TruthConstraint.CATCHPHRASE && !answer.startsWith(card.catchphrase())) throw new ApiException(HttpStatus.BAD_REQUEST, "TRUTH_CATCHPHRASE_REQUIRED", "这轮要以“" + card.catchphrase() + "”开头");
        if (constraint == TruthConstraint.FIVE_CHARS && answer.codePointCount(0, answer.length()) > 5) throw new ApiException(HttpStatus.BAD_REQUEST, "TRUTH_FIVE_CHARS_REQUIRED", "这轮回答不能超过5个字");
        return answer;
    }
    private String truncate(String value, int max) { return value.codePointCount(0, value.length()) <= max ? value : value.substring(0, value.offsetByCodePoints(0, max)); }
    private String inviteCode() { for (int attempt = 0; attempt < 20; attempt++) { String code = "%06d".formatted(random.nextInt(1_000_000)); if (!rooms.existsByInviteCodeAndStatusIn(code, ACTIVE_STATUSES)) return code; } throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "TRUTH_INVITE_UNAVAILABLE", "暂时无法创建探案房间，请重试"); }
    private ApiException activeRoomError(TruthGameRoomEntity room) { return new ApiException(HttpStatus.CONFLICT, "ACTIVE_TRUTH_ROOM_EXISTS", "你已有进行中的探案对局", Map.of("activeRoomId", room.getId())); }
    private void requireMember(TruthGameRoomEntity room, String userId) { if (!room.getUndercoverUserId().equals(userId) && !userId.equals(room.getDetectiveUserId())) throw new ApiException(HttpStatus.FORBIDDEN, "TRUTH_ROOM_FORBIDDEN", "你不是这个探案房间的成员"); }
    private void requireUndercover(TruthGameRoomEntity room, String userId) { if (!room.getUndercoverUserId().equals(userId)) throw new ApiException(HttpStatus.FORBIDDEN, "TRUTH_UNDERCOVER_ONLY", "只有本局卧底可以操作"); }
    private void requireDetective(TruthGameRoomEntity room, String userId) { if (!userId.equals(room.getDetectiveUserId())) throw new ApiException(HttpStatus.FORBIDDEN, "TRUTH_DETECTIVE_ONLY", "只有本局侦探可以操作"); }
    private void requireStatus(TruthGameRoomEntity room, TruthGameStatus expected, String message) { if (room.getStatus() != expected) throw new ApiException(HttpStatus.CONFLICT, "TRUTH_STATE_CONFLICT", message, Map.of("currentStatus", room.getStatus().name(), "expectedStatus", expected.name())); }
}
