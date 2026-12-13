package com.haven.haven_backend.itinerary.dto.response;

import com.haven.haven_backend.common.enums.Visibility;

import java.util.UUID;


public record ItineraryResponse(
    UUID itineraryExternalId,
    String title,
    String description,
    Visibility visibility,
    UUID creatorExternalId
) {
}
