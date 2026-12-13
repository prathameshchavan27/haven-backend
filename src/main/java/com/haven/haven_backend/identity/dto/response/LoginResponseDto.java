package com.haven.haven_backend.identity.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

public record LoginResponseDto (
        UUID externalId,
        String accessToken,
        String refreshToken
) {
}
