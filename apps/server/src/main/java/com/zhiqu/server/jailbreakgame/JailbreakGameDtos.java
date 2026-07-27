package com.zhiqu.server.jailbreakgame;

import com.zhiqu.server.auth.AuthDtos.UserResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

final class JailbreakGameDtos {
    private JailbreakGameDtos() { }

    record CreateRoomRequest(@Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId) { }
    record JoinRoomRequest(@Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId,
                           @Pattern(regexp = "^[0-9]{6}$", message = "邀请码必须是6位数字") String inviteCode) { }
    record RoleRequest(@Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId,
                       @NotNull JailbreakRole role) { }
    record IdempotentRequest(@Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId) { }
    record CommandRequest(@Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId,
                          @NotBlank @Size(max = 800, message = "命令不能超过800字") String command) { }

    record MemberView(UserResponse user, JailbreakRole role, boolean ready) { }
    record AudioClip(String id, int index, String url, String mimeType, int durationMillis) { }
    record IntelView(String levelName, String target, List<String> bannedWords, List<String> hints,
                     int sentAudioCount, FeedbackView feedback) { }
    record OperatorView(List<AudioClip> audioClips, OperatorFeedback feedback) { }
    record FeedbackView(JailbreakFeedbackOutcome outcome, String guardReply, String reason, String evidence) { }
    record OperatorFeedback(String message, boolean retryAvailable) { }

    record JailbreakSnapshot(
            String id,
            String inviteCode,
            JailbreakGameStatus status,
            boolean host,
            JailbreakRole currentUserRole,
            List<MemberView> members,
            int levelNumber,
            int roundNumber,
            int hp,
            int attemptsUsed,
            int attemptsRemaining,
            String resolutionError,
            IntelView intel,
            OperatorView operator,
            long version,
            Instant expiresAt,
            Instant createdAt,
            Instant completedAt
    ) { }
}
