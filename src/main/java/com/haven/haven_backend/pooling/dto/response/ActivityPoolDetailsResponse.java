package com.haven.haven_backend.pooling.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record ActivityPoolDetailsResponse(
        String activityName,
        String location,
        UUID targetWaypointId,
        String targetWaypointName,
        String meetingPoint,
        LocalDateTime activityTime,
        Integer durationMinutes,
        BigDecimal pricePerPerson,
        String description,
        String bookingUrl
) implements PoolDetailsResponse {
}
