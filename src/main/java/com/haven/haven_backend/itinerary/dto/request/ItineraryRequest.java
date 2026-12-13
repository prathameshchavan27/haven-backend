package com.haven.haven_backend.itinerary.dto.request;

import com.haven.haven_backend.common.enums.Visibility;

public record ItineraryRequest(
    String title,
    String description,
    Visibility visibility,
    Integer stateId
) {
}
