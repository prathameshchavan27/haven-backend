package com.haven.haven_backend.common.ratelimit;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class RedisRateLimitService implements RateLimitService {
    private final StringRedisTemplate redisTemplate;

    private static final DefaultRedisScript<Long> RATE_LIMIT_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    local current = redis.call('INCR', KEYS[1])

                    if current == 1 then
                        redis.call('PEXPIRE', KEYS[1], ARGV[1])
                    end

                    return current
                    """,
                    Long.class
            );


    @Override
    public RateLimitResult checkRateLimit(
            String key,
            RateLimitRule rule
    ) {
        String redisKey = "haven:rate-limit:" + key;

        Long count = redisTemplate.execute(
                RATE_LIMIT_SCRIPT,
                List.of(redisKey),
                String.valueOf(rule.window().toMillis())
        );

        if (count == null) {
            return new RateLimitResult(false, 0);
        }

        long remaining = Math.max(0, rule.limit() - count);

        return new RateLimitResult(
                count <= rule.limit(),
                remaining
        );
    }

    @Override
    public void reset(String key) {
        String redisKey = "haven:rate-limit:" + key;
        redisTemplate.delete(redisKey);
    }
}
