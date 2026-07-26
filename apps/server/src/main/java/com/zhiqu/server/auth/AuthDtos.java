package com.zhiqu.server.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {
    }

    public record RegisterRequest(
            @Pattern(regexp = "^[A-Za-z0-9_]{4,24}$", message = "用户名须为4-24位字母、数字或下划线") String username,
            @Size(min = 8, max = 72, message = "密码须为8-72位") String password,
            @Size(min = 2, max = 20, message = "昵称须为2-20个字符") String nickname
    ) {
    }

    public record LoginRequest(
            @NotBlank(message = "请输入用户名") String username,
            @NotBlank(message = "请输入密码") String password
    ) {
    }

    public record RefreshRequest(
            @NotBlank(message = "缺少刷新令牌") String refreshToken
    ) {
    }

    public record UserResponse(String id, String username, String nickname) {
        public static UserResponse from(UserAccount user) {
            return new UserResponse(user.getId(), user.getUsername(), user.getNickname());
        }
    }

    public record AuthResponse(
            String accessToken,
            String refreshToken,
            long accessTokenExpiresInSeconds,
            UserResponse user
    ) {
    }
}
