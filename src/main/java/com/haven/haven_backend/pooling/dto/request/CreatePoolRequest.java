package com.haven.haven_backend.pooling.dto.request;

import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.common.enums.VehicleCategory;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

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
        VehicleCategory vehicleCategory,
        @Future LocalDateTime departureTime,

        // activity
        Long activityId,
        LocalDateTime activityTime,
        BigDecimal price
) {}
