package com.haven.haven_backend.pooling.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record JoinPoolRequest(
        @NotNull @Min(1) Integer requestedSeats
) {}
