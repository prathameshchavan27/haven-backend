package com.haven.haven_backend.pooling.dto.request;

import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.common.enums.VehicleCategory;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record CreatePoolRequest(
        PoolType type,
        UUID hostelHubId,
        Integer capacity,
        Boolean creatorJoining,

        // transport
        String pickupLocation,
        UUID targetWaypointId,
        VehicleCategory vehicleCategory,
        LocalDateTime departureTime,

        // activity
        Long activityId,
        LocalDateTime activityTime,
        BigDecimal price
) {}
