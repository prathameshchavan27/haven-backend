package com.haven.haven_backend.pooling.dto.request;

import jakarta.validation.constraints.NotBlank;

public record HostelRequest(
        @NotBlank String hostelName,
        @NotBlank String cityLocation
) {
}
