package com.haven.haven_backend.web;

import com.haven.haven_backend.common.config.WebSecurityConfig;
import com.haven.haven_backend.common.ratelimit.RateLimitService;
import com.haven.haven_backend.identity.entity.User;
import com.haven.haven_backend.identity.service.JwtService;
import com.haven.haven_backend.identity.service.UserService;
import com.haven.haven_backend.pooling.controller.PoolController;
import com.haven.haven_backend.pooling.service.PoolService;
import com.haven.haven_backend.support.TestSecurity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Same filter chain as SecurityIntegrationTest, but with a real JwtService so tokens are actually signed and parsed.
 */
@WebMvcTest(controllers = PoolController.class)
@Import({WebSecurityConfig.class, JwtService.class})
class TokenTypeIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private JwtService jwtService;

    @MockitoBean private PoolService poolService;
    @MockitoBean private UserService userService;
    @MockitoBean private RateLimitService rateLimitService;

    private final UUID userId = UUID.randomUUID();
    private final UUID poolId = UUID.randomUUID();
    private final User user = TestSecurity.user(1L, userId);

    @Test
    void accessTokenAsBearerIsAccepted() throws Exception {
        when(userService.getUserByExternalId(userId)).thenReturn(user);

        mvc.perform(get("/v1/pools/{id}/members/me", poolId)
                        .header("Authorization", "Bearer " + jwtService.generateAccessToken(user)))
                .andExpect(status().isOk());
    }

    @Test
    void refreshTokenAsBearerIs401() throws Exception {
        String refreshToken = jwtService.generateRefreshToken(user, UUID.randomUUID().toString());

        mvc.perform(get("/v1/pools/{id}/members/me", poolId)
                        .header("Authorization", "Bearer " + refreshToken))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(userService, poolService);
    }
}
