package com.zhiqu.server.mentor;

import com.zhiqu.server.auth.AuthDtos.UserResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class MentorDtos {
    private MentorDtos() {}

    public record CreateRoomRequest(
            @Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId,
            @NotBlank(message = "请选择关卡") String taskId
    ) {}

    public record JoinRoomRequest(
            @Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId,
            @Pattern(regexp = "^[0-9]{6}$", message = "邀请码必须是6位数字") String inviteCode
    ) {}

    public record SubmissionRequest(
            @Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId,
            @Size(min = 1, max = 200) String roleItem,
            @Size(min = 1, max = 200) String sceneItem,
            @Size(min = 1, max = 200) String toneItem,
            @Size(min = 1, max = 200) String requirementItem,
            @Size(min = 1, max = 2000, message = "提示词须为1-2000个字符") String promptText
    ) {}

    public record ReviewRequest(
            @Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId,
            boolean goalChecked,
            boolean contextChecked,
            boolean formatChecked,
            boolean constraintChecked,
            @Size(min = 1, max = 1000, message = "请填写指导说明") String suggestion,
            @Size(min = 1, max = 2000, message = "请填写优化后的提示词") String optimizedPrompt
    ) {
        boolean hasAnyCheck() {
            return goalChecked || contextChecked || formatChecked || constraintChecked;
        }
    }

    public record ConfirmRequest(
            @Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId
    ) {}

    public record TaskItems(
            List<String> roles,
            List<String> scenes,
            List<String> tones,
            List<String> requirements,
            List<String> checkItems
    ) {}

    public record LearningTaskResponse(
            String id,
            String slug,
            String title,
            String description,
            TaskItems items
    ) {}

    public record SubmissionResponse(
            String roleItem,
            String sceneItem,
            String toneItem,
            String requirementItem,
            String promptText,
            Instant createdAt
    ) {}

    public record ReviewResponse(
            boolean goalChecked,
            boolean contextChecked,
            boolean formatChecked,
            boolean constraintChecked,
            String suggestion,
            String optimizedPrompt,
            Instant createdAt
    ) {}

    public record RoomSnapshot(
            String id,
            String taskId,
            String taskTitle,
            String inviteCode,
            RoomStatus status,
            RoomRole currentUserRole,
            UserResponse mentor,
            UserResponse novice,
            SubmissionResponse submission,
            ReviewResponse review,
            String badgeCode,
            Instant expiresAt,
            Instant createdAt,
            Instant completedAt
    ) {}
}
