package com.haven.haven_backend.common.ratelimit;

public interface RateLimitService {

    RateLimitResult checkRateLimit(
            String key,
            RateLimitRule rule
    );

    void reset(String key);
}