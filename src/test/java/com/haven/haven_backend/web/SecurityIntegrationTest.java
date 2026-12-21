package com.haven.haven_backend.web;

import com.haven.haven_backend.common.config.WebSecurityConfig;
import com.haven.haven_backend.common.enums.ApprovalStatus;
import com.haven.haven_backend.common.enums.PoolStatus;
import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.common.ratelimit.RateLimitResult;
import com.haven.haven_backend.common.ratelimit.RateLimitService;
import com.haven.haven_backend.identity.entity.User;
import com.haven.haven_backend.identity.service.JwtService;
import com.haven.haven_backend.identity.service.UserService;
import com.haven.haven_backend.pooling.controller.PoolController;
import com.haven.haven_backend.pooling.dto.response.PoolMemberResponse;
import com.haven.haven_backend.pooling.dto.response.PoolResponse;
import com.haven.haven_backend.pooling.service.PoolService;
import com.haven.haven_backend.support.TestSecurity;
import io.jsonwebtoken.ExpiredJwtException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Runs the real security filter chain (WebSecurityConfig + JwtAuthFilter) and GlobalExceptionHandler
 * in front of PoolController, with services mocked.
 */
@WebMvcTest(controllers = PoolController.class)
@Import(WebSecurityConfig.class)
class SecurityIntegrationTest {

    @Autowired private MockMvc mvc;

    @MockitoBean private PoolService poolService;
    @MockitoBean private JwtService jwtService;
    @MockitoBean private UserService userService;
    @MockitoBean private RateLimitService rateLimitService;

    private final UUID userId = UUID.randomUUID();
    private final UUID poolId = UUID.randomUUID();
    private static final String CREATE_BODY = "{\"type\":\"TRANSPORT\",\"hostelHubId\":\"" + UUID.randomUUID() + "\",\"capacity\":4}";

    private PoolResponse pool() {
        return new PoolResponse(poolId, PoolType.TRANSPORT, userId, null, 4, 0, 4, PoolStatus.OPEN, null, null, null);
    }

    private void tokenIsValid() {
        User user = TestSecurity.user(1L, userId);
        when(jwtService.getUserExternalIdFromAccessToken("good")).thenReturn(userId);
        when(userService.getUserByExternalId(userId)).thenReturn(user);
        when(rateLimitService.checkRateLimit(any(), any())).thenReturn(new RateLimitResult(true, 0));
    }

    @Test
    void publicGetNeedsNoToken() throws Exception {
        when(poolService.getPool(poolId)).thenReturn(pool());

        mvc.perform(get("/v1/pools/{id}", poolId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.externalId").value(poolId.toString()));
    }

    @Test
    void memberListIsPublic() throws Exception {
        when(poolService.getPoolMembers(poolId)).thenReturn(List.of());

        mvc.perform(get("/v1/pools/{id}/members", poolId))
                .andExpect(status().isOk());
    }

    @Test
    void myMembershipRequiresLogin() throws Exception {
        mvc.perform(get("/v1/pools/{id}/members/me", poolId))
                .andExpect(status().isForbidden());
        verifyNoInteractions(poolService);
    }

    @Test
    void myMembershipWorksWithValidToken() throws Exception {
        tokenIsValid();
        when(poolService.getMyMembership(poolId)).thenReturn(new PoolMemberResponse(
                UUID.randomUUID(), poolId, userId, "user1", null, ApprovalStatus.PENDING, 1));

        mvc.perform(get("/v1/pools/{id}/members/me", poolId).header("Authorization", "Bearer good"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approvalStatus").value("PENDING"));
    }

    @Test
    void protectedEndpointRejectsAnonymousRequest() throws Exception {
        mvc.perform(post("/v1/pools").contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
                .andExpect(status().isForbidden());
        verifyNoInteractions(poolService);
    }

    @Test
    void protectedEndpointAcceptsValidToken() throws Exception {
        tokenIsValid();
        when(poolService.createPool(any())).thenReturn(pool());

        mvc.perform(post("/v1/pools")
                        .header("Authorization", "Bearer good")
                        .contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
                .andExpect(status().isCreated());
    }

    @Test
    void expiredTokenIs401WithBody() throws Exception {
        when(jwtService.getUserExternalIdFromAccessToken("old")).thenThrow(new ExpiredJwtException(null, null, "JWT expired"));

        mvc.perform(post("/v1/pools")
                        .header("Authorization", "Bearer old")
                        .contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("JWT expired"));
        verifyNoInteractions(poolService);
    }

    @Test
    void bareBearerHeaderIsTreatedAsAnonymous() throws Exception {
        mvc.perform(post("/v1/pools")
                        .header("Authorization", "Bearer")
                        .contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
                .andExpect(status().isForbidden());
        verifyNoInteractions(jwtService);
    }

    @Test
    void unexpectedServerErrorIsA500NotAnEmpty200() throws Exception {
        tokenIsValid();
        when(poolService.createPool(any())).thenThrow(new NullPointerException("boom"));

        mvc.perform(post("/v1/pools")
                        .header("Authorization", "Bearer good")
                        .contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.errorCode").value("INTERNAL_ERROR"));
    }

    @Test
    void poolCreationOverRateLimitIs429() throws Exception {
        tokenIsValid();
        when(rateLimitService.checkRateLimit(any(), any())).thenReturn(new RateLimitResult(false, 0));

        // MockMvc leaves servletPath empty; under Tomcat it is the path after the /api context.
        mvc.perform(post("/v1/pools")
                        .with(request -> {
                            request.setServletPath("/v1/pools");
                            return request;
                        })
                        .header("Authorization", "Bearer good")
                        .contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"));
        verifyNoInteractions(poolService);
    }
}
