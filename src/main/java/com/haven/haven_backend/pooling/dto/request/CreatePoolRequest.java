package com.haven.haven_backend.pooling.dto.request;

import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.common.enums.VehicleCategory;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record CreatePoolRequest(
        @NotNull PoolType type,
        UUID hostelHubId,
        @NotNull @Min(1) Integer capacity,
        Boolean creatorJoining,

        // transport
        String pickupLocation,
        UUID targetWaypointId,
        @Size(max = 150) String targetDestinationName,
        VehicleCategory vehicleCategory,
        @Future LocalDateTime departureTime,

        // activity
        Long activityId,
        LocalDateTime activityTime,
        BigDecimal price
) {}
