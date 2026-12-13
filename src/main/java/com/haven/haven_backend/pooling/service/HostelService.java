package com.haven.haven_backend.pooling.service;

import com.haven.haven_backend.pooling.dto.request.HostelPatchRequest;
import com.haven.haven_backend.pooling.dto.request.HostelRequest;
import com.haven.haven_backend.pooling.dto.response.HostelResponse;
import com.haven.haven_backend.pooling.dto.response.PoolResponse;

import java.util.List;
import java.util.UUID;

public interface HostelService {
    HostelResponse createHostel(HostelRequest request);

    HostelResponse getHostelByExternalId(UUID externalId);

    HostelResponse updateHostel(UUID externalId, HostelPatchRequest request);

    List<HostelResponse> getAllHostels();

    HostelResponse getHostelByQrSlugKey(String qrSlugKey);

    List<PoolResponse> getPoolsForHostel(UUID externalId);
}
