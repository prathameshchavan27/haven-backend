package com.haven.haven_backend.support;

import com.haven.haven_backend.identity.entity.User;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

public final class TestSecurity {

    private TestSecurity() {}

    public static User user(Long id, UUID externalId) {
        return User.builder()
                .id(id)
                .externalId(externalId)
                .email("user" + id + "@haven.test")
                .username("user" + id)
                .passwordHash("hash")
                .build();
    }

    public static void authenticateAs(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities())
        );
    }

    public static void clear() {
        SecurityContextHolder.clearContext();
    }
}
