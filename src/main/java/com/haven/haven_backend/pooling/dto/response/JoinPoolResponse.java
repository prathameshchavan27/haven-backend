package com.haven.haven_backend.pooling.dto.response;

import com.haven.haven_backend.common.enums.ApprovalStatus;

import java.util.UUID;

public record JoinPoolResponse(
        UUID poolMemberExternalId,
        UUID poolExternalId,
        Integer requestedSeats,
        ApprovalStatus approvalStatus
) {}