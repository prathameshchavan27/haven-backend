package com.haven.haven_backend.identity.controller;

import com.haven.haven_backend.common.exceptions.GlobalExceptionHandler;
import com.haven.haven_backend.identity.entity.User;
import com.haven.haven_backend.identity.service.AuthRateLimiter;
import com.haven.haven_backend.identity.service.AuthService;
import com.haven.haven_backend.identity.service.JwtService;
import com.haven.haven_backend.identity.service.RefreshTokenStore;
import com.haven.haven_backend.identity.service.UserService;
import com.haven.haven_backend.support.TestSecurity;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Real AuthController, AuthService and JwtService wired to an in-memory token store,
 * so login → refresh → logout runs with real signed tokens.
 */
class RefreshTokenFlowTest {

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        JwtService jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "jwtSecretKey", "test-secret-key-that-is-long-enough-for-hs256-signing");

        User user = TestSecurity.user(1L, UUID.randomUUID());
        AuthenticationManager authenticationManager = mock(AuthenticationManager.class);
        when(authenticationManager.authenticate(any()))
                .thenReturn(new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
        UserService userService = mock(UserService.class);
        when(userService.getUserByExternalId(user.getExternalId())).thenReturn(user);

        AuthService authService = new AuthService(authenticationManager, jwtService, userService, new InMemoryRefreshTokenStore(),
                mock(AuthRateLimiter.class));
        mvc = MockMvcBuilders.standaloneSetup(new AuthController(userService, authService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private Cookie login() throws Exception {
        return mvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.c\",\"password\":\"pw\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("refreshToken");
    }

    private Cookie refresh(Cookie refreshCookie) throws Exception {
        return mvc.perform(post("/v1/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("refreshToken");
    }

    @Test
    void refreshTokenUsedAfterLogoutIs401() throws Exception {
        Cookie refreshCookie = login();

        mvc.perform(post("/v1/auth/logout").cookie(refreshCookie)).andExpect(status().isOk());

        mvc.perform(post("/v1/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rotatedRefreshTokenCannotBeReused() throws Exception {
        Cookie original = login();
        Cookie rotated = refresh(original);

        mvc.perform(post("/v1/auth/refresh").cookie(original))
                .andExpect(status().isUnauthorized());
        refresh(rotated);
    }

    private static class InMemoryRefreshTokenStore implements RefreshTokenStore {
        private final Map<String, UUID> tokens = new ConcurrentHashMap<>();

        @Override
        public void save(String tokenId, UUID userExternalId, Duration ttl) {
            tokens.put(tokenId, userExternalId);
        }

        @Override
        public boolean consume(String tokenId) {
            return tokens.remove(tokenId) != null;
        }

        @Override
        public void revoke(String tokenId) {
            tokens.remove(tokenId);
        }
    }
}
