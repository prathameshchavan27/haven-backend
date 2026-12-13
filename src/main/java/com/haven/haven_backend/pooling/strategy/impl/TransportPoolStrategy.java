package com.haven.haven_backend.pooling.strategy.impl;

import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.itinerary.entity.Waypoint;
import com.haven.haven_backend.itinerary.repository.WaypointRepository;
import com.haven.haven_backend.pooling.dto.request.CreatePoolRequest;
import com.haven.haven_backend.pooling.dto.response.PoolDetailsResponse;
import com.haven.haven_backend.pooling.entity.Pool;
import com.haven.haven_backend.pooling.entity.TransportPoolDetails;
import com.haven.haven_backend.pooling.mapper.PoolMapper;
import com.haven.haven_backend.pooling.repository.TransportPoolDetailsRepository;
import com.haven.haven_backend.pooling.strategy.PoolStrategy;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TransportPoolStrategy implements PoolStrategy {
    private final TransportPoolDetailsRepository transportPoolDetailsRepository;
    private final PoolMapper poolMapper;
    private final WaypointRepository waypointRepository;
    @Override
    public PoolType getType() {
        return PoolType.TRANSPORT;
    }

    @Override
    public void createDetails(Pool pool, CreatePoolRequest request) {
        Waypoint waypoint = waypointRepository.findByExternalId(request.targetWaypointId())
                .orElseThrow(() -> new ResourceNotFoundException("WAYPOINT", request.targetWaypointId()));

        TransportPoolDetails details = TransportPoolDetails.builder()
                .poolId(pool.getId())
                .customPickupLocation(request.pickupLocation())
                .departureTime(request.departureTime())
                .targetWaypointId(waypoint.getId())
                .vehicleCategory(request.vehicleCategory())
                .build();

        transportPoolDetailsRepository.save(details);

    }

    @Override
    public PoolDetailsResponse getDetailsResponse(Pool pool) {

        TransportPoolDetails details =
                transportPoolDetailsRepository.findByPoolId(pool.getId())
                        .orElseThrow();

        // The waypoint can be deleted from its itinerary later; show the pool without a destination instead of failing.
        Waypoint waypoint = waypointRepository.findById(details.getTargetWaypointId()).orElse(null);

        return poolMapper.toTransportDetailsResponse(details, waypoint);
    }
}
