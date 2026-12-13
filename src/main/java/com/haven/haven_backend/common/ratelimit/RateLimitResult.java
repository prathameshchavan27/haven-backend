package com.haven.haven_backend.common.ratelimit;

public record RateLimitResult(
        boolean allowed,
        long remainingRequests
) {}