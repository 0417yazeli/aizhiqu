package com.zhiqu.server.magic;

import com.zhiqu.server.auth.AuthDtos.UserResponse;
import com.zhiqu.server.mentor.RoomRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class MagicGameDtos {
    private MagicGameDtos() {}

    public record CreateRoomRequest(
            @Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId
    ) {}

    public record JoinRoomRequest(
            @Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId,
            @Pattern(regexp = "^[0-9]{6}$", message = "邀请码必须是6位数字") String inviteCode
    ) {}

    public record CastRequest(
            @Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId,
            @Size(min = 4, max = 4, message = "请选择4个魔法词条") List<@NotBlank @Size(max = 30) String> terms
    ) {}

    public record SwapRequest(
            @Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "请求编号格式错误") String requestId
    ) {}

    public record MagicGameSnapshot(
            String id,
            String inviteCode,
            MagicGameStatus status,
            RoomRole currentUserRole,
            UserResponse mentor,
            UserResponse novice,
            List<String> mentorTerms,
            String mentorPrompt,
            String mentorImageUrl,
            List<String> noviceTerms,
            String novicePrompt,
            String noviceImageUrl,
            Integer matchScore,
            String nextRoomId,
            Instant expiresAt,
            Instant createdAt,
            Instant completedAt
    ) {}
}
