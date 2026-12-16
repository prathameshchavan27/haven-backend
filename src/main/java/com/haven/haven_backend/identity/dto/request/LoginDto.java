package com.haven.haven_backend.identity.dto.request;

import jakarta.validation.constraints.NotBlank;

public record LoginDto(
        @NotBlank String email,
        @NotBlank String password
) {

}
