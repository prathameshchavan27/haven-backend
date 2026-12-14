package com.haven.haven_backend.identity.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class RedisRefreshTokenStore implements RefreshTokenStore {

    private static final String PREFIX = "haven:refresh-token:";

    private final StringRedisTemplate redisTemplate;

    @Override
    public void save(String tokenId, UUID userExternalId, Duration ttl) {
        redisTemplate.opsForValue().set(PREFIX + tokenId, userExternalId.toString(), ttl);
    }

    @Override
    public boolean consume(String tokenId) {
        // Unlike the cache, Redis failures are not swallowed: if we can't verify a token, we must not accept it.
        return Boolean.TRUE.equals(redisTemplate.delete(PREFIX + tokenId));
    }

    @Override
    public void revoke(String tokenId) {
        redisTemplate.delete(PREFIX + tokenId);
    }
}
