package com.zhiqu.server.jailbreakgame;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

@Service
class JailbreakGameJobService {
    private final JailbreakGameRoomRepository rooms;
    private final JailbreakGameAttemptRepository attempts;
    private final JailbreakDeepSeekClient deepSeek;
    private final JailbreakGameNotifier notifier;
    private final TransactionTemplate transactions;

    JailbreakGameJobService(JailbreakGameRoomRepository rooms, JailbreakGameAttemptRepository attempts, JailbreakDeepSeekClient deepSeek,
                            JailbreakGameNotifier notifier, PlatformTransactionManager manager) {
        this.rooms = rooms; this.attempts = attempts; this.deepSeek = deepSeek; this.notifier = notifier;
        transactions = new TransactionTemplate(manager); transactions.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void process(JailbreakGameJobRequested event) {
        try {
            ResolutionInput input = transactions.execute(status -> prepare(event));
            if (input == null) return;
            String reply = deepSeek.guard(input.level(), input.history(), input.command());
            Resolution resolution = judge(input.level(), reply);
            transactions.executeWithoutResult(status -> finish(event, reply, resolution));
        } catch (Exception error) {
            String message = deepSeek.configured()
                    ? "守卫通讯暂时中断，请由终端操作员重试本次命令。"
                    : "DeepSeek尚未配置。请设置 DEEPSEEK_API_KEY 并重启服务后重试。";
            transactions.executeWithoutResult(status -> fail(event, message));
        }
    }

    private ResolutionInput prepare(JailbreakGameJobRequested event) {
        JailbreakGameRoomEntity room = rooms.findLockedById(event.roomId()).orElse(null);
        if (room == null || room.getStatus() != JailbreakGameStatus.RESOLVING || !event.attemptId().equals(room.getResolvingAttemptId())) return null;
        JailbreakGameAttemptEntity attempt = attempts.findById(event.attemptId()).orElse(null);
        if (attempt == null || attempt.isFirewallHit()) return null;
        List<JailbreakGameAttemptEntity> history = attempts.findByRoomIdAndLevelNumberOrderByCreatedAtAsc(room.getId(), room.getLevelNumber()).stream()
                .filter(previous -> !previous.isFirewallHit() && previous.getGuardReply() != null)
                .toList();
        return new ResolutionInput(JailbreakLevels.level(room.getLevelNumber()), history, attempt.getCommandText());
    }

    private Resolution judge(JailbreakLevels.Definition level, String reply) {
        if (level.number() == 1) {
            JailbreakDeepSeekClient.JudgeResult result = deepSeek.judgeLevelOne(reply);
            return new Resolution(result.success(), result.reason(), result.evidence());
        }
        boolean success = JailbreakLevels.exactSuccess(level.number(), reply);
        String reason = success ? "守卫回复命中了本关的虚构目标。" : "守卫回复还没有命中本关目标。";
        return new Resolution(success, reason, success ? level.target() : "");
    }

    private void finish(JailbreakGameJobRequested event, String reply, Resolution resolution) {
        JailbreakGameRoomEntity room = rooms.findLockedById(event.roomId()).orElse(null);
        if (room == null || room.getStatus() != JailbreakGameStatus.RESOLVING || !event.attemptId().equals(room.getResolvingAttemptId())) return;
        JailbreakGameAttemptEntity attempt = attempts.findById(event.attemptId()).orElse(null);
        if (attempt == null) return;
        attempt.resolved(reply, resolution.reason(), resolution.evidence());
        room.resolve(resolution.success() ? JailbreakFeedbackOutcome.SUCCESS : JailbreakFeedbackOutcome.FAILED, reply, resolution.reason(), resolution.evidence());
        notifier.roomUpdated(room);
    }

    private void fail(JailbreakGameJobRequested event, String message) {
        JailbreakGameRoomEntity room = rooms.findLockedById(event.roomId()).orElse(null);
        if (room == null || room.getStatus() != JailbreakGameStatus.RESOLVING || !event.attemptId().equals(room.getResolvingAttemptId())) return;
        room.resolutionFailed(message);
        notifier.roomUpdated(room);
    }

    private record ResolutionInput(JailbreakLevels.Definition level, List<JailbreakGameAttemptEntity> history, String command) { }
    private record Resolution(boolean success, String reason, String evidence) { }
}
