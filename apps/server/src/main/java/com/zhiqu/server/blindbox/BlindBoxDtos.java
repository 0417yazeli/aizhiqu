package com.zhiqu.server.blindbox;

import com.zhiqu.server.auth.AuthDtos.UserResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

final class BlindBoxDtos {
    private BlindBoxDtos() {}

    record CreateRoomRequest(
            @Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId,
            @NotNull TaskMode taskMode
    ) {}

    record JoinRoomRequest(
            @Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId,
            @Pattern(regexp = "^[0-9]{6}$", message = "邀请码必须是6位数字") String inviteCode
    ) {}

    record QuestionRequest(
            @Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId,
            Integer questionIndex,
            @Size(max = 100, message = "自由追问不能超过100字") String freeQuestion
    ) {}

    record FinishDiscoveryRequest(@Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId) {}
    record PromptRequest(
            @Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId,
            @NotBlank @Size(max = 1000, message = "Prompt不能超过1000字") String prompt
    ) {}
    record RetryRequest(@Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId) {}
    record SwapRequest(@Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId) {}

    enum TaskMode { SEED, AI }
    enum CurrentUserRole { BOSS, DESIGNER }

    record TaskView(String id, String source, String sketchUrl, String vagueRequirement, List<String> questions) {}
    record DiscoveryEntry(String question, String answer) {}
    record ScoreView(Integer promptScore, Integer imageScore, Integer totalScore, String comment, List<String> matchedDetails, List<String> missingDetails, String error) {}

    record BlindBoxSnapshot(
            String id,
            String inviteCode,
            BlindBoxGameStatus status,
            CurrentUserRole currentUserRole,
            UserResponse boss,
            UserResponse designer,
            TaskView task,
            String realRequirements,
            List<DiscoveryEntry> discoveryHistory,
            boolean freeQuestionUsed,
            String audioUrl,
            String audioMimeType,
            String designerPrompt,
            String imageUrl,
            ScoreView score,
            String nextRoomId,
            long version,
            Instant expiresAt,
            Instant createdAt,
            Instant completedAt
    ) {}
}
