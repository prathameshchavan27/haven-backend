package com.haven.haven_backend.identity.dto.request;

public record LoginDto(
        String email,
        String password
) {

}
