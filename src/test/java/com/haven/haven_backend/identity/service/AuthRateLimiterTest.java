package com.haven.haven_backend.identity.service;

import com.haven.haven_backend.common.exceptions.RateLimitExceededException;
import com.haven.haven_backend.common.ratelimit.RateLimitResult;
import com.haven.haven_backend.common.ratelimit.RateLimitService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthRateLimiterTest {

    @Mock private RateLimitService rateLimitService;

    @InjectMocks
    private AuthRateLimiter limiter;

    @Test
    void loginChecksIpThenNormalisedEmail() {
        when(rateLimitService.checkRateLimit("login:ip:10.0.0.1", AuthRateLimiter.LOGIN_PER_IP))
                .thenReturn(new RateLimitResult(true, 19));
        when(rateLimitService.checkRateLimit("login:email:asha@example.com", AuthRateLimiter.LOGIN_PER_EMAIL))
                .thenReturn(new RateLimitResult(true, 4));

        assertThatCode(() -> limiter.checkLogin("10.0.0.1", " Asha@Example.com "))
                .doesNotThrowAnyException();
    }

    @Test
    void sixthLoginAttemptForAnEmailIsRejectedWithWindowAsRetryAfter() {
        when(rateLimitService.checkRateLimit("login:ip:10.0.0.1", AuthRateLimiter.LOGIN_PER_IP))
                .thenReturn(new RateLimitResult(true, 14));
        when(rateLimitService.checkRateLimit("login:email:a@b.c", AuthRateLimiter.LOGIN_PER_EMAIL))
                .thenReturn(new RateLimitResult(false, 0));

        assertThatThrownBy(() -> limiter.checkLogin("10.0.0.1", "a@b.c"))
                .isInstanceOfSatisfying(RateLimitExceededException.class,
                        ex -> assertThat(ex.getRetryAfterSeconds()).isEqualTo(60));
    }

    @Test
    void blockedIpDoesNotSpendTheEmailBudget() {
        when(rateLimitService.checkRateLimit("login:ip:10.0.0.1", AuthRateLimiter.LOGIN_PER_IP))
                .thenReturn(new RateLimitResult(false, 0));

        assertThatThrownBy(() -> limiter.checkLogin("10.0.0.1", "a@b.c"))
                .isInstanceOf(RateLimitExceededException.class);
        verify(rateLimitService, never()).checkRateLimit(eq("login:email:a@b.c"), any());
    }

    @Test
    void successResetsOnlyTheEmailCounter() {
        limiter.onLoginSuccess("A@B.c");

        verify(rateLimitService).reset("login:email:a@b.c");
        verify(rateLimitService, never()).reset(startsWith("login:ip:"));
    }

    @Test
    void signupOverLimitIsRejected() {
        when(rateLimitService.checkRateLimit("signup:ip:10.0.0.1", AuthRateLimiter.SIGNUP_PER_IP))
                .thenReturn(new RateLimitResult(false, 0));

        assertThatThrownBy(() -> limiter.checkSignup("10.0.0.1"))
                .isInstanceOf(RateLimitExceededException.class);
    }
}
