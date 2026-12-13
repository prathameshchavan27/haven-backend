package com.haven.haven_backend.pooling.dto.response;

import com.haven.haven_backend.common.enums.PoolStatus;
import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.common.enums.VehicleCategory;

import java.time.LocalDateTime;
import java.util.UUID;

public record PoolResponse(
        UUID externalId,
        PoolType type,
        UUID ownerId,
        UUID hostelHubId,
        Integer capacity,
        Integer filledSeats,
        Integer availableSeats,
        PoolStatus status,
        PoolDetailsResponse details,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}