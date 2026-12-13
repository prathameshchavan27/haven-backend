package com.haven.haven_backend.identity.dto.request;

import lombok.Data;

public record SignUpDto (
        String email,
        String password,
        String username
) {
}
