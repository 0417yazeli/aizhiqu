package com.zhiqu.server.auth;

import com.zhiqu.server.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;

import static com.zhiqu.server.auth.AuthDtos.AuthResponse;
import static com.zhiqu.server.auth.AuthDtos.LoginRequest;
import static com.zhiqu.server.auth.AuthDtos.RegisterRequest;
import static com.zhiqu.server.auth.AuthDtos.UserResponse;

@Service
public class AuthService {
    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public AuthService(
            UserRepository users,
            RefreshTokenRepository refreshTokens,
            PasswordEncoder passwordEncoder,
            TokenService tokenService
    ) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String username = request.username().toLowerCase(Locale.ROOT);
        if (users.existsByUsernameIgnoreCase(username)) {
            throw new ApiException(HttpStatus.CONFLICT, "USERNAME_TAKEN", "这个用户名已经被使用");
        }
        UserAccount user = users.save(new UserAccount(
                username,
                passwordEncoder.encode(request.password()),
                request.nickname().trim()
        ));
        return issueTokenPair(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        UserAccount user = users.findByUsernameIgnoreCase(request.username().trim())
                .filter(candidate -> "ACTIVE".equals(candidate.getStatus()))
                .filter(candidate -> passwordEncoder.matches(request.password(), candidate.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "用户名或密码错误"));
        return issueTokenPair(user);
    }

    @Transactional
    public AuthResponse refresh(String rawRefreshToken) {
        RefreshToken stored = refreshTokens.findByTokenHash(tokenService.hashRefreshToken(rawRefreshToken))
                .filter(token -> token.isActive(Instant.now()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "REFRESH_TOKEN_INVALID", "登录已过期，请重新登录"));
        stored.revoke();
        UserAccount user = users.findById(stored.getUserId())
                .filter(candidate -> "ACTIVE".equals(candidate.getStatus()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "USER_UNAVAILABLE", "账号当前不可用"));
        return issueTokenPair(user);
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokens.findByTokenHash(tokenService.hashRefreshToken(rawRefreshToken)).ifPresent(RefreshToken::revoke);
    }

    @Transactional(readOnly = true)
    public UserResponse currentUser(String userId) {
        return users.findById(userId).map(UserResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "请重新登录"));
    }

    private AuthResponse issueTokenPair(UserAccount user) {
        String rawRefreshToken = tokenService.createRefreshToken();
        refreshTokens.save(new RefreshToken(
                user.getId(),
                tokenService.hashRefreshToken(rawRefreshToken),
                tokenService.refreshExpiry()
        ));
        return new AuthResponse(
                tokenService.createAccessToken(user),
                rawRefreshToken,
                tokenService.accessTokenExpiresInSeconds(),
                UserResponse.from(user)
        );
    }
}
