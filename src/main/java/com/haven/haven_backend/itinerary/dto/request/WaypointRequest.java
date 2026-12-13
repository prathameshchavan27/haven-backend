package com.haven.haven_backend.itinerary.dto.request;

import java.util.Map;

public record WaypointRequest(
        String locationName,
        String mapUrl,
        Integer sequencePosition,
        String city,
        Integer stateId,
        String timeWindow,
        Map<String, Object> activityNotes
) {
}
