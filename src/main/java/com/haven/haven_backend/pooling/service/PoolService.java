package com.haven.haven_backend.pooling.service;

import com.haven.haven_backend.common.enums.PoolStatus;
import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.pooling.dto.request.CreatePoolRequest;
import com.haven.haven_backend.pooling.dto.request.UpdatePoolRequest;
import com.haven.haven_backend.pooling.dto.response.JoinPoolResponse;
import com.haven.haven_backend.pooling.dto.response.PoolMemberResponse;
import com.haven.haven_backend.pooling.dto.response.PoolResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.parameters.P;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface PoolService {
    PoolResponse createPool(CreatePoolRequest request);

    PoolResponse getPool(UUID poolExternalId);

    PoolResponse updatePool(UUID poolExternalId, UpdatePoolRequest request);

    JoinPoolResponse joinPool(UUID poolExternalId, Integer requestedSeats);

    String lock(UUID poolExternalId);

    String depart(UUID poolExternalId);

    String cancel(UUID poolExternalId);

    Page<PoolResponse> getPools(
            Pageable pageable,
            PoolType type,
            PoolStatus status
    );

    List<PoolMemberResponse> getPoolMembers(UUID poolExternalId);

    PoolMemberResponse getMyMembership(UUID poolExternalId);
}
