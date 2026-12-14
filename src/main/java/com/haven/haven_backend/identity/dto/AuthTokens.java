package com.haven.haven_backend.identity.dto;

import java.util.UUID;

/**
 * Tokens issued by AuthService. The refresh token only ever leaves the server in an HttpOnly cookie,
 * never in a response body.
 */
public record AuthTokens(
        UUID externalId,
        String accessToken,
        String refreshToken
) {
}
