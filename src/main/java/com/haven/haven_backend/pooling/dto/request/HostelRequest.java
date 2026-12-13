package com.haven.haven_backend.pooling.dto.request;

import com.haven.haven_backend.common.enums.HostelStatus;

import java.util.UUID;

public record HostelRequest(
        String hostelName,
        String cityLocation
) {
}
