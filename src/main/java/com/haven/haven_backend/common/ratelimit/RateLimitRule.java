package com.haven.haven_backend.common.ratelimit;

import java.time.Duration;

public record RateLimitRule(
        int limit,
        Duration window
) {}