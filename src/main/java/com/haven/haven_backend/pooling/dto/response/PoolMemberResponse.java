package com.haven.haven_backend.pooling.dto.response;

import com.haven.haven_backend.common.enums.ApprovalStatus;

import java.util.UUID;

public record PoolMemberResponse(
    UUID externalId,
    UUID poolExternalId,
    UUID passengerId,
    String username,
    ApprovalStatus approvalStatus,
    Integer requestedSeats
) {
}
