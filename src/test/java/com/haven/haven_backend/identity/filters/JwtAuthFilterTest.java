package com.haven.haven_backend.identity.filters;

import com.haven.haven_backend.common.ratelimit.RateLimitResult;
import com.haven.haven_backend.common.ratelimit.RateLimitRule;
import com.haven.haven_backend.common.ratelimit.RateLimitService;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.identity.entity.User;
import com.haven.haven_backend.identity.service.JwtService;
import com.haven.haven_backend.identity.service.UserService;
import com.haven.haven_backend.support.TestSecurity;
import io.jsonwebtoken.security.SignatureException;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtAuthFilterTest {

    @Mock private JwtService jwtService;
    @Mock private UserService userService;
    @Mock private RateLimitService rateLimitService;
    @Mock private HandlerExceptionResolver handlerExceptionResolver;
    @Mock private FilterChain chain;

    private JwtAuthFilter filter;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    private final UUID externalId = UUID.randomUUID();
    private final User user = TestSecurity.user(1L, externalId);

    @BeforeEach
    void setUp() {
        filter = new JwtAuthFilter(jwtService, userService, rateLimitService);
        ReflectionTestUtils.setField(filter, "handlerExceptionResolver", handlerExceptionResolver);
        request = new MockHttpServletRequest("GET", "/v1/pools");
        request.setServletPath("/v1/pools");
        response = new MockHttpServletResponse();
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    private void validToken() {
        request.addHeader("Authorization", "Bearer good-token");
        when(jwtService.getUserExternalIdFromAccessToken("good-token")).thenReturn(externalId);
        when(userService.getUserByExternalId(externalId)).thenReturn(user);
    }

    @Test
    void requestWithoutHeaderPassesThroughAnonymously() throws Exception {
        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verifyNoInteractions(jwtService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Basic dXNlcjpwYXNz", "Bearer", "BearerXYZ", "Bearer ", "Bearer    "})
    void malformedOrEmptyBearerHeaderPassesThroughWithoutParsing(String header) throws Exception {
        request.addHeader("Authorization", header);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verifyNoInteractions(jwtService, handlerExceptionResolver);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void validTokenAuthenticatesTheUser() throws Exception {
        validToken();

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isNotNull();
        assertThat(auth.getPrincipal()).isSameAs(user);
        assertThat(auth.isAuthenticated()).isTrue();
    }

    @Test
    void invalidTokenIsHandedToResolverAndStopsTheChain() throws Exception {
        request.addHeader("Authorization", "Bearer bad-token");
        SignatureException failure = new SignatureException("bad signature");
        when(jwtService.getUserExternalIdFromAccessToken("bad-token")).thenThrow(failure);

        filter.doFilter(request, response, chain);

        verify(handlerExceptionResolver).resolveException(eq(request), eq(response), isNull(), eq(failure));
        verify(chain, never()).doFilter(any(), any());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void tokenForDeletedUserIsHandedToResolver() throws Exception {
        request.addHeader("Authorization", "Bearer good-token");
        when(jwtService.getUserExternalIdFromAccessToken("good-token")).thenReturn(externalId);
        ResourceNotFoundException failure = new ResourceNotFoundException("USER", externalId);
        when(userService.getUserByExternalId(externalId)).thenThrow(failure);

        filter.doFilter(request, response, chain);

        verify(handlerExceptionResolver).resolveException(eq(request), eq(response), isNull(), eq(failure));
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void alreadyAuthenticatedRequestDoesNotReloadUser() throws Exception {
        TestSecurity.authenticateAs(user);
        request.addHeader("Authorization", "Bearer good-token");
        when(jwtService.getUserExternalIdFromAccessToken("good-token")).thenReturn(externalId);

        filter.doFilter(request, response, chain);

        verifyNoInteractions(userService);
        verify(chain).doFilter(request, response);
    }

    @Test
    void exceptionsFromLaterInTheChainAreNotSwallowed() throws Exception {
        validToken();
        RuntimeException downstream = new RuntimeException("controller blew up");
        doThrow(downstream).when(chain).doFilter(request, response);

        assertThatThrownBy(() -> filter.doFilter(request, response, chain)).isSameAs(downstream);
        verifyNoInteractions(handlerExceptionResolver);
    }

    @Test
    void poolCreationWithinLimitIsAllowed() throws Exception {
        request.setMethod("POST");
        validToken();
        when(rateLimitService.checkRateLimit(
                "pool-create:" + externalId, new RateLimitRule(5, Duration.ofMinutes(1))))
                .thenReturn(new RateLimitResult(true, 0));

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void poolCreationOverLimitIsRejectedWith429() throws Exception {
        request.setMethod("POST");
        validToken();
        when(rateLimitService.checkRateLimit(any(), any())).thenReturn(new RateLimitResult(false, 0));

        filter.doFilter(request, response, chain);

        verify(chain, never()).doFilter(any(), any());
        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getHeader("X-RateLimit-Limit")).isEqualTo("5");
        assertThat(response.getHeader("X-RateLimit-Remaining")).isEqualTo("0");
        assertThat(response.getHeader("Retry-After")).isEqualTo("60");
    }

    @Test
    void otherAuthenticatedRequestsAreNotRateLimited() throws Exception {
        validToken();

        filter.doFilter(request, response, chain);

        verifyNoInteractions(rateLimitService);
    }
}
