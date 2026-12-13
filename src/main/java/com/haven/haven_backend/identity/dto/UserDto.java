package com.haven.haven_backend.identity.dto;

import lombok.Data;

import java.util.UUID;

public record UserDto (
        UUID externalId,
        String email,
        String username
) {
}
