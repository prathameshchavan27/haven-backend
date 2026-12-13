package com.haven.haven_backend.pooling.cache;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class RedisCacheService implements CacheService {

    private static final String PREFIX = "haven:cache:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public <T> Optional<T> get(String key, Class<T> type) {
        try {
            String json = redisTemplate.opsForValue().get(PREFIX + key);

            if (json == null) {
                return Optional.empty();
            }

            return Optional.of(objectMapper.readValue(json, type));

        } catch (Exception e) {
            log.warn("Cache read failed for key: {}", key, e);
            return Optional.empty();
        }
    }

    @Override
    public <T> void put(String key, T value, Duration ttl) {
        try {
            String json = objectMapper.writeValueAsString(value);

            redisTemplate.opsForValue()
                    .set(PREFIX + key, json, ttl);

        } catch (Exception e) {
            log.warn("Cache write failed for key: {}", key, e);
        }
    }

    @Override
    public void evict(String key) {
        try {
            redisTemplate.delete(PREFIX + key);

        } catch (Exception e) {
            log.warn("Cache eviction failed for key: {}", key, e);
        }
    }
}