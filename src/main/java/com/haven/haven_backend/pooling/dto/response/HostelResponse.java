package com.haven.haven_backend.pooling.dto.response;

import java.util.UUID;

public record HostelResponse(
        UUID externalId,
        String hostelName,
        String cityLocation,
        String qrSlugKey,
        String status
) {
}
