package com.haven.haven_backend.pooling.dto.response;

import com.haven.haven_backend.common.enums.VehicleCategory;

import java.time.LocalDateTime;
import java.util.UUID;

public record TransportPoolDetailsResponse(
        String customPickupLocation,
        UUID targetWaypointId,
        String targetWaypointName,
        String targetDestinationName,
        VehicleCategory vehicleCategory,
        LocalDateTime departureTime
) implements PoolDetailsResponse {
}
