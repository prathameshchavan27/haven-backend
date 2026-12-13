package com.haven.haven_backend.pooling.strategy.impl;

import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.pooling.dto.request.CreatePoolRequest;
import com.haven.haven_backend.pooling.dto.response.PoolDetailsResponse;
import com.haven.haven_backend.pooling.entity.Pool;
import com.haven.haven_backend.pooling.strategy.PoolStrategy;
import org.springframework.stereotype.Component;

@Component
public class ActivityPoolStrategy implements PoolStrategy {

    @Override
    public PoolType getType() {
        return PoolType.ACTIVITY;
    }

    @Override
    public void createDetails(
            Pool pool,
            CreatePoolRequest request
    ) {
        // create ActivityPoolDetails
    }

    @Override
    public PoolDetailsResponse getDetailsResponse(Pool pool) {
        // retrieve ActivityPoolDetails
        return null;
    }
}