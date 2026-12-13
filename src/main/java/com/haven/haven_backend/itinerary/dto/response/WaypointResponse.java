package com.haven.haven_backend.itinerary.dto.response;

import java.util.Map;
import java.util.UUID;

public record WaypointResponse(
        UUID externalId,
        String locationName,
        String mapUrl,
        Integer sequencePosition,
        String timeWindow,
        Map<String, Object> activityNotes
) {
}
