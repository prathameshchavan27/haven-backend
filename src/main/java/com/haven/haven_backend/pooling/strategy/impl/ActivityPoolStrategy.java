package com.haven.haven_backend.pooling.strategy.impl;

import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.itinerary.entity.Waypoint;
import com.haven.haven_backend.itinerary.repository.WaypointRepository;
import com.haven.haven_backend.pooling.dto.request.CreatePoolRequest;
import com.haven.haven_backend.pooling.dto.response.PoolDetailsResponse;
import com.haven.haven_backend.pooling.entity.ActivityPoolDetails;
import com.haven.haven_backend.pooling.entity.Pool;
import com.haven.haven_backend.pooling.mapper.PoolMapper;
import com.haven.haven_backend.pooling.repository.ActivityPoolDetailsRepository;
import com.haven.haven_backend.pooling.strategy.PoolStrategy;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ActivityPoolStrategy implements PoolStrategy {
    private final ActivityPoolDetailsRepository activityPoolDetailsRepository;
    private final PoolMapper poolMapper;
    private final WaypointRepository waypointRepository;

    @Override
    public PoolType getType() {
        return PoolType.ACTIVITY;
    }

    @Override
    public void createDetails(Pool pool, CreatePoolRequest request) {
        if (request.activityTime() == null) {
            throw new IllegalArgumentException("activityTime is required for activity pools");
        }

        // The waypoint is optional: an activity doesn't have to be in an itinerary.
        Waypoint waypoint = null;
        if (request.targetWaypointId() != null) {
            waypoint = waypointRepository.findByExternalId(request.targetWaypointId())
                    .orElseThrow(() -> new ResourceNotFoundException("WAYPOINT", request.targetWaypointId()));
        }

        String activityName = trimToNull(request.activityName());
        if (activityName == null && waypoint != null) {
            activityName = waypoint.getLocationName();
        }
        if (activityName == null) {
            throw new IllegalArgumentException("activityName is required when no targetWaypointId is given");
        }

        ActivityPoolDetails details = ActivityPoolDetails.builder()
                .poolId(pool.getId())
                .activityName(activityName)
                .targetWaypointId(waypoint != null ? waypoint.getId() : null)
                .meetingPoint(trimToNull(request.meetingPoint()))
                .activityTime(request.activityTime())
                .durationMinutes(request.durationMinutes())
                .pricePerPerson(request.pricePerPerson())
                .description(trimToNull(request.description()))
                .bookingUrl(trimToNull(request.bookingUrl()))
                .build();

        activityPoolDetailsRepository.save(details);
    }

    @Override
    public PoolDetailsResponse getDetailsResponse(Pool pool) {
        // Activity pools created before details were stored have none; show them without details.
        ActivityPoolDetails details = activityPoolDetailsRepository.findByPoolId(pool.getId()).orElse(null);
        if (details == null) {
            return null;
        }

        Waypoint waypoint = details.getTargetWaypointId() != null
                ? waypointRepository.findById(details.getTargetWaypointId()).orElse(null)
                : null;

        return poolMapper.toActivityDetailsResponse(details, waypoint);
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
