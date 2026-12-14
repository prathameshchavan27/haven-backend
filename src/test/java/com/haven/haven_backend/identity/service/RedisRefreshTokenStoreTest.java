package com.haven.haven_backend.identity.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisRefreshTokenStoreTest {

    @Mock private StringRedisTemplate redisTemplate;
    @Mock private ValueOperations<String, String> valueOps;

    private RedisRefreshTokenStore store;

    @BeforeEach
    void setUp() {
        store = new RedisRefreshTokenStore(redisTemplate);
    }

    @Test
    void saveStoresUserUnderPrefixedKeyWithTtl() {
        UUID userId = UUID.randomUUID();
        when(redisTemplate.opsForValue()).thenReturn(valueOps);

        store.save("abc", userId, Duration.ofDays(30));

        verify(valueOps).set("haven:refresh-token:abc", userId.toString(), Duration.ofDays(30));
    }

    @Test
    void consumeSucceedsOnlyWhenKeyWasPresent() {
        when(redisTemplate.delete("haven:refresh-token:abc")).thenReturn(true);
        when(redisTemplate.delete("haven:refresh-token:gone")).thenReturn(false);

        assertThat(store.consume("abc")).isTrue();
        assertThat(store.consume("gone")).isFalse();
    }

    @Test
    void consumeFailsClosedWhenRedisIsDown() {
        when(redisTemplate.delete("haven:refresh-token:abc"))
                .thenThrow(new RedisConnectionFailureException("down"));

        assertThatThrownBy(() -> store.consume("abc")).isInstanceOf(RedisConnectionFailureException.class);
    }

    @Test
    void revokeDeletesTheKey() {
        store.revoke("abc");

        verify(redisTemplate).delete("haven:refresh-token:abc");
    }
}
