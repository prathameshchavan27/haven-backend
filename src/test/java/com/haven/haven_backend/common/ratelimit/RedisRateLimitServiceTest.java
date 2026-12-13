package com.haven.haven_backend.common.ratelimit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisRateLimitServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @InjectMocks
    private RedisRateLimitService rateLimitService;

    private final RateLimitRule threePerMinute = new RateLimitRule(3, Duration.ofMinutes(1));

    @SuppressWarnings("unchecked")
    private void redisCountIs(Long count) {
        when(redisTemplate.execute(any(RedisScript.class), eq(List.of("haven:rate-limit:k")), eq("60000")))
                .thenReturn(count);
    }

    @Test
    void firstRequestIsAllowedWithRemainingBudget() {
        redisCountIs(1L);

        assertThat(rateLimitService.checkRateLimit("k", threePerMinute))
                .isEqualTo(new RateLimitResult(true, 2));
    }

    @Test
    void requestAtTheLimitIsStillAllowed() {
        redisCountIs(3L);

        assertThat(rateLimitService.checkRateLimit("k", threePerMinute))
                .isEqualTo(new RateLimitResult(true, 0));
    }

    @Test
    void requestOverTheLimitIsDenied() {
        redisCountIs(4L);

        assertThat(rateLimitService.checkRateLimit("k", threePerMinute))
                .isEqualTo(new RateLimitResult(false, 0));
    }

    @Test
    void missingRedisResultIsDenied() {
        redisCountIs(null);

        assertThat(rateLimitService.checkRateLimit("k", threePerMinute))
                .isEqualTo(new RateLimitResult(false, 0));
    }

    @Test
    @SuppressWarnings("unchecked")
    void passesPrefixedKeyAndWindowInMillisToScript() {
        redisCountIs(1L);

        rateLimitService.checkRateLimit("k", threePerMinute);

        verify(redisTemplate).execute(any(RedisScript.class), eq(List.of("haven:rate-limit:k")), eq("60000"));
    }
}
