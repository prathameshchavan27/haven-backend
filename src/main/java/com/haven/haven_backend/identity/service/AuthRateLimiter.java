package com.haven.haven_backend.identity.service;

import com.haven.haven_backend.common.exceptions.RateLimitExceededException;
import com.haven.haven_backend.common.ratelimit.RateLimitResult;
import com.haven.haven_backend.common.ratelimit.RateLimitRule;
import com.haven.haven_backend.common.ratelimit.RateLimitService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthRateLimiter {
    static final RateLimitRule LOGIN_PER_IP = new RateLimitRule(20, Duration.ofMinutes(1));
    static final RateLimitRule LOGIN_PER_EMAIL = new RateLimitRule(5, Duration.ofMinutes(1));
    static final RateLimitRule SIGNUP_PER_IP = new RateLimitRule(10, Duration.ofMinutes(1));

    private final RateLimitService rateLimitService;

    public void checkLogin(String ip, String email) {
        check("login:ip:" + ip, LOGIN_PER_IP);
        check(loginEmailKey(email), LOGIN_PER_EMAIL);
    }

    public void onLoginSuccess(String email) {
        rateLimitService.reset(loginEmailKey(email));
    }

    public void checkSignup(String ip) {
        check("signup:ip:" + ip, SIGNUP_PER_IP);
    }

    private void check(String key, RateLimitRule rule) {
        RateLimitResult result = rateLimitService.checkRateLimit(key, rule);
        if (!result.allowed()) {
            // Log the rule (e.g. "login:email"), not the full key, so emails stay out of the logs
            log.warn("Auth rate limit hit: rule={}, limit={} per {}s",
                    key.substring(0, key.lastIndexOf(':')), rule.limit(), rule.window().toSeconds());
            // The counter expires at most one window after it started, so the window is a safe upper bound.
            throw new RateLimitExceededException(rule.window().toSeconds());
        }
    }

    private static String loginEmailKey(String email) {
        // Normalise so "Asha@Example.com " and "asha@example.com" share one counter.
        String normalised = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        return "login:email:" + normalised;
    }
}
