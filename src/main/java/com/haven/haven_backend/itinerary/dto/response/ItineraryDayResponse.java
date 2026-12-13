package com.haven.haven_backend.itinerary.dto.response;

import java.util.List;
import java.util.UUID;

public record ItineraryDayResponse(
        UUID externalId,
        Integer dayNumber,
        String imgUrl,
        List<WaypointResponse> waypoints
) {
}
