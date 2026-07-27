package com.zhiqu.server.truthgame;

import com.zhiqu.server.auth.AuthDtos.UserResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class TruthGameDtos {
    private TruthGameDtos() { }

    public record CreateRoomRequest(@Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId) { }
    public record JoinRoomRequest(@Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId, @Pattern(regexp = "^[0-9]{6}$", message = "邀请码必须是6位数字") String inviteCode) { }
    public record TextRequest(@Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId, @NotBlank(message = "请输入一句话") @Size(max = 80, message = "一句话不能超过80个字") String text) { }
    public record ConstraintRequest(@Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId, @NotNull(message = "请选择紧箍咒") TruthConstraint constraint) { }
    public record MirrorRequest(@Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId, @Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请选择一条有效消息") String messageId) { }
    public record SlotRequest(@Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId, @NotNull(message = "请选择嫌疑人") TruthGameSlot slot) { }
    public record EvidenceRequest(@Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId, @Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请选择一条有效消息") String messageId) { }
    public record ActionRequest(@Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId) { }

    public record CharacterCard(String id, String name, List<String> traits, String catchphrase, String speakingStyle) { }
    public record Message(String id, int roundNumber, TruthGameSpeaker speaker, String body, Instant createdAt) { }
    public record Tools(boolean mirrorAvailable, boolean constraintAvailable, boolean signalAvailable, boolean peekAvailable) { }
    public record Reveal(TruthGameSlot aiSlot, TruthGameSlot humanSlot, boolean detectiveCorrect, String evidenceExplanation, List<String> badges) { }
    public record TruthGameSnapshot(
            String id, String inviteCode, TruthGameStatus status, TruthGameRole currentUserRole,
            UserResponse undercover, UserResponse detective, CharacterCard character, TruthGameSlot controlledSlot,
            int roundNumber, TruthConstraint activeConstraint, List<Message> messages, boolean suspectsTyping,
            Tools tools, TruthGameSlot voteSlot, String evidenceMessageId, Reveal reveal,
            String nextRoomId, Instant expiresAt, Instant createdAt, Instant completedAt
    ) { }
    public record PeekResponse(String draft) { }
    public record MirrorResponse(String messageId, String hint) { }
}
