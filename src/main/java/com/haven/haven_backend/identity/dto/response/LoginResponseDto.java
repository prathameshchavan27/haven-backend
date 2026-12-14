package com.haven.haven_backend.identity.dto.response;

import java.util.UUID;

public record LoginResponseDto (
        UUID externalId,
        String accessToken
) {
}
