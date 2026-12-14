package com.haven.haven_backend.identity.service;

import com.haven.haven_backend.identity.dto.request.LoginDto;
import com.haven.haven_backend.identity.dto.response.LoginResponseDto;
import com.haven.haven_backend.identity.entity.User;
import com.haven.haven_backend.support.TestSecurity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private AuthenticationManager authenticationManager;
    @Mock private JwtService jwtService;
    @Mock private UserService userService;

    @InjectMocks
    private AuthService authService;

    private final UUID externalId = UUID.randomUUID();
    private final User user = TestSecurity.user(1L, externalId);

    @Test
    void loginAuthenticatesAndIssuesBothTokens() {
        Authentication authenticated = new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
        when(authenticationManager.authenticate(any())).thenReturn(authenticated);
        when(jwtService.generateAccessToken(user)).thenReturn("access");
        when(jwtService.generateRefreshToken(user)).thenReturn("refresh");

        LoginResponseDto response = authService.login(new LoginDto("a@b.c", "pw"));

        assertThat(response).isEqualTo(new LoginResponseDto(externalId, "access", "refresh"));
        ArgumentCaptor<Authentication> attempt = ArgumentCaptor.forClass(Authentication.class);
        verify(authenticationManager).authenticate(attempt.capture());
        assertThat(attempt.getValue().getPrincipal()).isEqualTo("a@b.c");
        assertThat(attempt.getValue().getCredentials()).isEqualTo("pw");
    }

    @Test
    void loginWithBadCredentialsIssuesNoTokens() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

        assertThatThrownBy(() -> authService.login(new LoginDto("a@b.c", "wrong")))
                .isInstanceOf(BadCredentialsException.class);
        verifyNoInteractions(jwtService);
    }

    @Test
    void refreshIssuesNewAccessTokenAndKeepsRefreshToken() {
        when(jwtService.getUserExternalIdFromRefreshToken("refresh")).thenReturn(externalId);
        when(userService.getUserByExternalId(externalId)).thenReturn(user);
        when(jwtService.generateAccessToken(user)).thenReturn("new-access");

        assertThat(authService.refreshToken("refresh"))
                .isEqualTo(new LoginResponseDto(externalId, "new-access", "refresh"));
    }

    @Test
    void logoutIsANoOp() {
        assertThatCode(() -> authService.logout("refresh")).doesNotThrowAnyException();
    }
}
