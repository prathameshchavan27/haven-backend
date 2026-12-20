package com.haven.haven_backend.common.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Runs before every other filter (including Spring Security) so that every log line written while
 * handling a request carries its request id, and writes one summary line per request.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    public static final String MDC_REQUEST_ID = "requestId";
    public static final String MDC_USER_ID = "userId";

    // A caller-supplied id is reused only if it is short and plain, so it can't inject fake log lines.
    private static final Pattern VALID_REQUEST_ID = Pattern.compile("[A-Za-z0-9-]{1,64}");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String requestId = resolveRequestId(request);
        MDC.put(MDC_REQUEST_ID, requestId);
        response.setHeader(REQUEST_ID_HEADER, requestId);

        long startNanos = System.nanoTime();
        try {
            filterChain.doFilter(request, response);
        } finally {
            logCompletedRequest(request, response.getStatus(), (System.nanoTime() - startNanos) / 1_000_000);
            MDC.remove(MDC_REQUEST_ID);
            MDC.remove(MDC_USER_ID);
        }
    }

    private String resolveRequestId(HttpServletRequest request) {
        String incoming = request.getHeader(REQUEST_ID_HEADER);
        if (incoming != null && VALID_REQUEST_ID.matcher(incoming).matches()) {
            return incoming;
        }
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    private void logCompletedRequest(HttpServletRequest request, int status, long durationMs) {
        String query = request.getQueryString();
        String target = query == null ? request.getRequestURI() : request.getRequestURI() + "?" + query;

        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            // CORS preflights add noise to every call from the frontend
            log.debug("{} {} -> {} in {} ms", request.getMethod(), target, status, durationMs);
        } else if (status >= 500) {
            log.error("{} {} -> {} in {} ms", request.getMethod(), target, status, durationMs);
        } else if (status >= 400) {
            log.warn("{} {} -> {} in {} ms", request.getMethod(), target, status, durationMs);
        } else {
            log.info("{} {} -> {} in {} ms", request.getMethod(), target, status, durationMs);
        }
    }
}
