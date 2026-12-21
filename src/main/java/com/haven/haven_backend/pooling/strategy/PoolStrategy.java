package com.haven.haven_backend.pooling.strategy;

import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.pooling.dto.request.CreatePoolRequest;
import com.haven.haven_backend.pooling.dto.request.UpdatePoolRequest;
import com.haven.haven_backend.pooling.dto.response.PoolDetailsResponse;
import com.haven.haven_backend.pooling.entity.Pool;

public interface PoolStrategy {
    PoolType getType();

    void createDetails(Pool pool, CreatePoolRequest request);

    PoolDetailsResponse getDetailsResponse(Pool pool);

    // Applies the type's editable fields; rejects fields that belong to the other pool type.
    void updateDetails(Pool pool, UpdatePoolRequest request);
}
