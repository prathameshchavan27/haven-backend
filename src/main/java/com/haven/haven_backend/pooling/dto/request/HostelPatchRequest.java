package com.haven.haven_backend.pooling.dto.request;

public record HostelPatchRequest(
        String hostelName,
        String cityLocation
) {
}
