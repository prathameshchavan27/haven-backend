package com.haven.haven_backend.identity.service;

import com.haven.haven_backend.common.exceptions.RateLimitExceededException;
import com.haven.haven_backend.identity.dto.AuthTokens;
import com.haven.haven_backend.identity.dto.request.LoginDto;
import com.haven.haven_backend.identity.entity.User;
import com.haven.haven_backend.support.TestSecurity;
import io.jsonwebtoken.ExpiredJwtException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private AuthenticationManager authenticationManager;
    @Mock private JwtService jwtService;
    @Mock private UserService userService;
    @Mock private RefreshTokenStore refreshTokenStore;
    @Mock private AuthRateLimiter authRateLimiter;

    @InjectMocks
    private AuthService authService;

    private final UUID externalId = UUID.randomUUID();
    private final User user = TestSecurity.user(1L, externalId);

    @Test
    void loginAuthenticatesIssuesBothTokensAndStoresRefreshTokenId() {
        Authentication authenticated = new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
        when(authenticationManager.authenticate(any())).thenReturn(authenticated);
        when(jwtService.generateAccessToken(user)).thenReturn("access");
        ArgumentCaptor<String> tokenId = ArgumentCaptor.forClass(String.class);
        when(jwtService.generateRefreshToken(eq(user), tokenId.capture())).thenReturn("refresh");

        AuthTokens tokens = authService.login(new LoginDto("a@b.c", "pw"), "10.0.0.1");

        assertThat(tokens).isEqualTo(new AuthTokens(externalId, "access", "refresh"));
        verify(refreshTokenStore).save(tokenId.getValue(), externalId, JwtService.REFRESH_TOKEN_TTL);
        ArgumentCaptor<Authentication> attempt = ArgumentCaptor.forClass(Authentication.class);
        verify(authenticationManager).authenticate(attempt.capture());
        assertThat(attempt.getValue().getPrincipal()).isEqualTo("a@b.c");
        assertThat(attempt.getValue().getCredentials()).isEqualTo("pw");
        verify(authRateLimiter).checkLogin("10.0.0.1", "a@b.c");
        verify(authRateLimiter).onLoginSuccess("a@b.c");
    }

    @Test
    void loginWithBadCredentialsIssuesNoTokens() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

        assertThatThrownBy(() -> authService.login(new LoginDto("a@b.c", "wrong"), "10.0.0.1"))
                .isInstanceOf(BadCredentialsException.class);
        verifyNoInteractions(jwtService, refreshTokenStore);
        verify(authRateLimiter, never()).onLoginSuccess(anyString());
    }

    @Test
    void rateLimitedLoginNeverChecksThePassword() {
        doThrow(new RateLimitExceededException(60)).when(authRateLimiter).checkLogin("10.0.0.1", "a@b.c");

        assertThatThrownBy(() -> authService.login(new LoginDto("a@b.c", "pw"), "10.0.0.1"))
                .isInstanceOf(RateLimitExceededException.class);
        verifyNoInteractions(authenticationManager, jwtService, refreshTokenStore);
    }

    @Test
    void refreshConsumesOldTokenAndRotatesToANewOne() {
        when(jwtService.parseRefreshToken("refresh"))
                .thenReturn(new JwtService.RefreshTokenClaims(externalId, "old-id"));
        when(refreshTokenStore.consume("old-id")).thenReturn(true);
        when(userService.getUserByExternalId(externalId)).thenReturn(user);
        when(jwtService.generateAccessToken(user)).thenReturn("new-access");
        ArgumentCaptor<String> newId = ArgumentCaptor.forClass(String.class);
        when(jwtService.generateRefreshToken(eq(user), newId.capture())).thenReturn("new-refresh");

        assertThat(authService.refreshToken("refresh"))
                .isEqualTo(new AuthTokens(externalId, "new-access", "new-refresh"));
        assertThat(newId.getValue()).isNotEqualTo("old-id");
        verify(refreshTokenStore).save(newId.getValue(), externalId, JwtService.REFRESH_TOKEN_TTL);
    }

    @Test
    void refreshWithRevokedTokenIsRejected() {
        when(jwtService.parseRefreshToken("refresh"))
                .thenReturn(new JwtService.RefreshTokenClaims(externalId, "old-id"));
        when(refreshTokenStore.consume("old-id")).thenReturn(false);

        assertThatThrownBy(() -> authService.refreshToken("refresh"))
                .isInstanceOf(AuthenticationServiceException.class);
        verify(jwtService, never()).generateAccessToken(any());
        verify(refreshTokenStore, never()).save(anyString(), any(), any());
    }

    @Test
    void logoutRevokesTheRefreshToken() {
        when(jwtService.parseRefreshToken("refresh"))
                .thenReturn(new JwtService.RefreshTokenClaims(externalId, "token-id"));

        authService.logout("refresh");

        verify(refreshTokenStore).revoke("token-id");
    }

    @Test
    void logoutWithInvalidTokenStillSucceeds() {
        when(jwtService.parseRefreshToken("expired")).thenThrow(new ExpiredJwtException(null, null, "JWT expired"));

        assertThatCode(() -> authService.logout("expired")).doesNotThrowAnyException();
        verifyNoInteractions(refreshTokenStore);
    }
}
