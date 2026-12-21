package com.haven.haven_backend.pooling.strategy.impl;

import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.itinerary.entity.Waypoint;
import com.haven.haven_backend.itinerary.repository.WaypointRepository;
import com.haven.haven_backend.pooling.dto.request.CreatePoolRequest;
import com.haven.haven_backend.pooling.dto.request.UpdatePoolRequest;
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

        String location = trimToNull(request.location());
        if (location == null && waypoint != null) {
            location = waypoint.getLocationName();
        }
        if (location == null) {
            throw new IllegalArgumentException("location is required when no targetWaypointId is given");
        }

        ActivityPoolDetails details = ActivityPoolDetails.builder()
                .poolId(pool.getId())
                .activityName(activityName)
                .location(location)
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

    @Override
    public void updateDetails(Pool pool, UpdatePoolRequest request) {
        if (request.hasTransportFields()) {
            throw new IllegalArgumentException("Transport fields can't be set on an ACTIVITY pool");
        }
        if (!request.hasActivityFields()) {
            return;
        }

        ActivityPoolDetails details = activityPoolDetailsRepository.findByPoolId(pool.getId())
                .orElseThrow(() -> new IllegalStateException("This pool has no activity details to update."));

        if (request.activityName() != null) {
            String activityName = trimToNull(request.activityName());
            if (activityName == null) {
                throw new IllegalArgumentException("activityName can't be blank");
            }
            details.setActivityName(activityName);
        }
        if (request.location() != null) {
            String location = trimToNull(request.location());
            if (location == null) {
                throw new IllegalArgumentException("location can't be blank");
            }
            details.setLocation(location);
        }
        if (request.meetingPoint() != null) {
            details.setMeetingPoint(trimToNull(request.meetingPoint()));
        }
        if (request.activityTime() != null) {
            details.setActivityTime(request.activityTime());
        }
        if (request.durationMinutes() != null) {
            details.setDurationMinutes(request.durationMinutes());
        }
        if (request.pricePerPerson() != null) {
            details.setPricePerPerson(request.pricePerPerson());
        }
        if (request.description() != null) {
            details.setDescription(trimToNull(request.description()));
        }
        if (request.bookingUrl() != null) {
            details.setBookingUrl(trimToNull(request.bookingUrl()));
        }
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
