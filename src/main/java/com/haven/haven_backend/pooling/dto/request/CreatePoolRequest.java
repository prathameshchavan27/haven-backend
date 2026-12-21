package com.haven.haven_backend.pooling.dto.request;

import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.common.enums.VehicleCategory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record CreatePoolRequest(
        @NotNull PoolType type,
        UUID hostelHubId,
        @NotNull @Min(1) Integer capacity,
        Boolean creatorJoining,

        // optional itinerary waypoint, used by both types
        UUID targetWaypointId,

        // transport
        String pickupLocation,
        @Size(max = 150) String targetDestinationName,
        VehicleCategory vehicleCategory,
        @Future LocalDateTime departureTime,

        // activity
        @Size(max = 150) String activityName,
        @Size(max = 150) String location,
        @Size(max = 150) String meetingPoint,
        @Future LocalDateTime activityTime,
        @Min(1) Integer durationMinutes,
        @DecimalMin("0") BigDecimal pricePerPerson,
        @Size(max = 1000) String description,
        @Size(max = 500) @Pattern(regexp = "https?://.+", message = "must be an http or https link") String bookingUrl
) {}
