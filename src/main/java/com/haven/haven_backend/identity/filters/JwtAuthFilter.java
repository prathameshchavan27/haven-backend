package com.haven.haven_backend.identity.filters;

import com.haven.haven_backend.common.logging.RequestLoggingFilter;
import com.haven.haven_backend.common.ratelimit.RateLimitResult;
import com.haven.haven_backend.common.ratelimit.RateLimitRule;
import com.haven.haven_backend.common.ratelimit.RateLimitService;
import com.haven.haven_backend.identity.entity.User;
import com.haven.haven_backend.identity.service.JwtService;
import com.haven.haven_backend.identity.service.UserService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    // 5 pool creations per user per 60 seconds; also drives the 429 response headers
    private static final RateLimitRule POOL_CREATE_RATE_LIMIT = new RateLimitRule(5, Duration.ofMinutes(1));

    private final JwtService jwtService;
    private final UserService userService;
    private final RateLimitService rateLimitService;

    @Autowired
    @Qualifier("handlerExceptionResolver")
    private HandlerExceptionResolver handlerExceptionResolver;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {

        final String requestTokenHeader = request.getHeader("Authorization");
        if (requestTokenHeader == null || !requestTokenHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = requestTokenHeader.substring("Bearer ".length()).trim();
        if (token.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }

        User user = null;
        try {
            UUID userId = jwtService.getUserExternalIdFromAccessToken(token);

            if (userId != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                user = userService.getUserByExternalId(userId);
                UsernamePasswordAuthenticationToken authenticationToken =
                        new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
                authenticationToken.setDetails(
                        new WebAuthenticationDetailsSource().buildDetails(request)
                );
                SecurityContextHolder.getContext().setAuthentication(authenticationToken);
                MDC.put(RequestLoggingFilter.MDC_USER_ID, user.getExternalId().toString());
            }
        } catch (Exception ex) {
            log.warn("Rejected access token: {}", ex.getMessage());
            handlerExceptionResolver.resolveException(request, response, null, ex);
            return;
        }

        if (user != null) {
            String requestPath = request.getServletPath();
            if(HttpMethod.POST.matches(request.getMethod()) && "/v1/pools".equals(requestPath)) {
                String key = "pool-create:" + user.getExternalId();

                RateLimitResult result = rateLimitService.checkRateLimit(key, POOL_CREATE_RATE_LIMIT);

                if(!result.allowed()) {
                    log.warn("Pool creation rate limit exceeded");
                    response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                    response.setHeader(
                            "X-RateLimit-Limit",
                            String.valueOf(POOL_CREATE_RATE_LIMIT.limit())
                    );

                    response.setHeader(
                            "X-RateLimit-Remaining",
                            String.valueOf(result.remainingRequests())
                    );

                    response.setHeader("Retry-After", String.valueOf(POOL_CREATE_RATE_LIMIT.window().toSeconds()));
                    return;
                }
            }
        }
        filterChain.doFilter(request, response);
    }
}
