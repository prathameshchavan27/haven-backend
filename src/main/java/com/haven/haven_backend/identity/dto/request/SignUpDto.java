package com.haven.haven_backend.identity.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SignUpDto (
        @NotBlank @Email String email,
        @NotBlank @Size(min = 8) String password,
        @NotBlank String username
) {
}
