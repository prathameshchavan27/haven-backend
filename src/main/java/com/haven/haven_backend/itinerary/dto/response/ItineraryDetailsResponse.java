package com.haven.haven_backend.itinerary.dto.response;

import com.haven.haven_backend.common.enums.Visibility;

import java.util.List;
import java.util.UUID;

public record ItineraryDetailsResponse(
        UUID externalId,
        String title,
        String description,
        Visibility visibility,
        Long totalClonesCount,
        UUID creatorExternalId,
        String imgUrl,
        boolean cloned,
        List<ItineraryDayResponse> days
) {
}
