package com.haven.haven_backend.pooling.strategy.impl;

import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.itinerary.entity.Waypoint;
import com.haven.haven_backend.itinerary.repository.WaypointRepository;
import com.haven.haven_backend.pooling.dto.request.CreatePoolRequest;
import com.haven.haven_backend.pooling.dto.request.UpdatePoolRequest;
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
        // The waypoint is optional: a pool can go somewhere that isn't in an itinerary yet.
        Waypoint waypoint = null;
        if (request.targetWaypointId() != null) {
            waypoint = waypointRepository.findByExternalId(request.targetWaypointId())
                    .orElseThrow(() -> new ResourceNotFoundException("WAYPOINT", request.targetWaypointId()));
        }

        String destinationName = request.targetDestinationName() != null && !request.targetDestinationName().isBlank()
                ? request.targetDestinationName().trim()
                : waypoint != null ? waypoint.getLocationName() : null;
        if (destinationName == null) {
            throw new IllegalArgumentException("targetDestinationName is required when no targetWaypointId is given");
        }

        TransportPoolDetails details = TransportPoolDetails.builder()
                .poolId(pool.getId())
                .customPickupLocation(request.pickupLocation())
                .departureTime(request.departureTime())
                .targetWaypointId(waypoint != null ? waypoint.getId() : null)
                .targetDestinationName(destinationName)
                .vehicleCategory(request.vehicleCategory())
                .build();

        transportPoolDetailsRepository.save(details);

    }

    @Override
    public PoolDetailsResponse getDetailsResponse(Pool pool) {

        TransportPoolDetails details =
                transportPoolDetailsRepository.findByPoolId(pool.getId())
                        .orElseThrow();

        // No waypoint yet, or it was deleted from its itinerary: the destination name is still shown.
        Waypoint waypoint = details.getTargetWaypointId() != null
                ? waypointRepository.findById(details.getTargetWaypointId()).orElse(null)
                : null;

        return poolMapper.toTransportDetailsResponse(details, waypoint);
    }

    @Override
    public void updateDetails(Pool pool, UpdatePoolRequest request) {
        if (request.hasActivityFields()) {
            throw new IllegalArgumentException("Activity fields can't be set on a TRANSPORT pool");
        }
        if (!request.hasTransportFields()) {
            return;
        }

        TransportPoolDetails details = transportPoolDetailsRepository.findByPoolId(pool.getId())
                .orElseThrow(() -> new IllegalStateException("This pool has no transport details to update."));

        if (request.targetDestinationName() != null) {
            if (request.targetDestinationName().isBlank()) {
                throw new IllegalArgumentException("targetDestinationName can't be blank");
            }
            details.setTargetDestinationName(request.targetDestinationName().trim());
        }
        if (request.pickupLocation() != null) {
            details.setCustomPickupLocation(request.pickupLocation().isBlank() ? null : request.pickupLocation().trim());
        }
        if (request.vehicleCategory() != null) {
            details.setVehicleCategory(request.vehicleCategory());
        }
        if (request.departureTime() != null) {
            details.setDepartureTime(request.departureTime());
        }
    }
}
