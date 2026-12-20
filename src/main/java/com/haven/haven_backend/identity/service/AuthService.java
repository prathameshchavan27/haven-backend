package com.haven.haven_backend.identity.service;

import com.haven.haven_backend.identity.dto.AuthTokens;
import com.haven.haven_backend.identity.dto.request.LoginDto;
import com.haven.haven_backend.identity.entity.User;

import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserService userService;
    private final RefreshTokenStore refreshTokenStore;
    private final AuthRateLimiter authRateLimiter;

    public AuthTokens login(LoginDto loginDto, String ipAddress) {
        authRateLimiter.checkLogin(ipAddress, loginDto.email());

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(loginDto.email(), loginDto.password())
            );
        } catch (AuthenticationException ex) {
            log.warn("Login failed from ip={}: {}", ipAddress, ex.getMessage());
            throw ex;
        }

        authRateLimiter.onLoginSuccess(loginDto.email());

        User user = (User) authentication.getPrincipal();
        log.info("Login succeeded: userId={}", user.getExternalId());
        return issueTokens(user);
    }

    /**
     * Exchanges a refresh token for a new access token and a new refresh token (rotation).
     * The old refresh token is consumed, so it cannot be used again.
     */
    public AuthTokens refreshToken(String refreshToken) {
        JwtService.RefreshTokenClaims claims = jwtService.parseRefreshToken(refreshToken);
        if (!refreshTokenStore.consume(claims.tokenId())) {
            log.warn("Rejected revoked refresh token: userId={}", claims.userExternalId());
            throw new AuthenticationServiceException("Refresh token has been revoked");
        }
        User user = userService.getUserByExternalId(claims.userExternalId());
        log.info("Tokens refreshed: userId={}", user.getExternalId());
        return issueTokens(user);
    }

    public void logout(String refreshToken) {
        try {
            JwtService.RefreshTokenClaims claims = jwtService.parseRefreshToken(refreshToken);
            refreshTokenStore.revoke(claims.tokenId());
            log.info("Logged out: userId={}", claims.userExternalId());
        } catch (JwtException ex) {
            // An invalid or expired token can't be used anyway; logout still succeeds.
            log.debug("Ignoring invalid refresh token on logout: {}", ex.getMessage());
        }
    }

    private AuthTokens issueTokens(User user) {
        String tokenId = UUID.randomUUID().toString();
        String accessToken = jwtService.generateAccessToken(user);
        String refreshToken = jwtService.generateRefreshToken(user, tokenId);
        refreshTokenStore.save(tokenId, user.getExternalId(), JwtService.REFRESH_TOKEN_TTL);
        return new AuthTokens(user.getExternalId(), accessToken, refreshToken);
    }
}
