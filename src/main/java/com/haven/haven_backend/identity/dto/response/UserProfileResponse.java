package com.haven.haven_backend.identity.dto.response;

import com.haven.haven_backend.common.enums.Gender;
import com.haven.haven_backend.common.enums.TravelTags;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

public record UserProfileResponse(
        UUID externalId,
        String username,
        Gender gender,
        String hometown,
        String stateName,
        String countryName,
        String countryIso,
        Boolean isProfileComplete,
        List<TravelTags> travelTags
) {
}
