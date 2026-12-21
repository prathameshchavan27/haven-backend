package com.haven.haven_backend.pooling.dto.response;

import com.haven.haven_backend.common.enums.ApprovalStatus;
import com.haven.haven_backend.common.enums.Gender;

import java.util.UUID;

public record PoolMemberResponse(
    UUID externalId,
    UUID poolExternalId,
    UUID passengerId,
    String username,
    Gender gender,
    ApprovalStatus approvalStatus,
    Integer requestedSeats
) {
}
