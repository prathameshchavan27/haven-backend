package com.haven.haven_backend.pooling.cache;

import com.haven.haven_backend.pooling.dto.response.HostelResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisCacheServiceTest {

    @Mock private StringRedisTemplate redisTemplate;
    @Mock private ValueOperations<String, String> valueOps;

    private RedisCacheService cacheService;

    private final HostelResponse hostel =
            new HostelResponse(UUID.randomUUID(), "Zostel", "Goa", "zostel-goa-ab12", "ACTIVE");

    @BeforeEach
    void setUp() {
        cacheService = new RedisCacheService(redisTemplate, JsonMapper.builder().build());
    }

    @Test
    void getReturnsDeserializedValueOnHit() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("haven:cache:slug")).thenReturn(JsonMapper.builder().build().writeValueAsString(hostel));

        assertThat(cacheService.get("slug", HostelResponse.class)).contains(hostel);
    }

    @Test
    void getReturnsEmptyOnMiss() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("haven:cache:slug")).thenReturn(null);

        assertThat(cacheService.get("slug", HostelResponse.class)).isEmpty();
    }

    @Test
    void getTreatsCorruptJsonAsMiss() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("haven:cache:slug")).thenReturn("{not json");

        assertThat(cacheService.get("slug", HostelResponse.class)).isEmpty();
    }

    @Test
    void getTreatsRedisOutageAsMiss() {
        when(redisTemplate.opsForValue()).thenThrow(new RedisConnectionFailureException("down"));

        assertThat(cacheService.get("slug", HostelResponse.class)).isEmpty();
    }

    @Test
    void putStoresJsonUnderPrefixedKeyWithTtl() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);

        cacheService.put("slug", hostel, Duration.ofMinutes(5));

        verify(valueOps).set(eq("haven:cache:slug"), anyString(), eq(Duration.ofMinutes(5)));
    }

    @Test
    void putSwallowsRedisOutage() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        doThrow(new RedisConnectionFailureException("down"))
                .when(valueOps).set(anyString(), anyString(), any(Duration.class));

        assertThatCode(() -> cacheService.put("slug", hostel, Duration.ofMinutes(5)))
                .doesNotThrowAnyException();
    }

    @Test
    void evictDeletesPrefixedKey() {
        cacheService.evict("slug");

        verify(redisTemplate).delete("haven:cache:slug");
    }

    @Test
    void evictSwallowsRedisOutage() {
        when(redisTemplate.delete("haven:cache:slug")).thenThrow(new RedisConnectionFailureException("down"));

        assertThatCode(() -> cacheService.evict("slug")).doesNotThrowAnyException();
    }
}
