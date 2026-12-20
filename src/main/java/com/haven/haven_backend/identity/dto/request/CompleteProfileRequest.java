package com.haven.haven_backend.identity.dto.request;

import com.haven.haven_backend.common.enums.Gender;
import com.haven.haven_backend.common.enums.TravelTags;

import java.util.List;

public record CompleteProfileRequest(
        String hometown,
        Integer stateId,
        List<TravelTags> travelTags,
        Gender gender
) {}
