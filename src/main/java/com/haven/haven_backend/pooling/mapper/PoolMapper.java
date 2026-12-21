package com.haven.haven_backend.pooling.mapper;

import com.haven.haven_backend.itinerary.entity.Waypoint;
import com.haven.haven_backend.pooling.dto.request.CreatePoolRequest;
import com.haven.haven_backend.pooling.dto.response.PoolResponse;
import com.haven.haven_backend.pooling.dto.response.PoolDetailsResponse;
import com.haven.haven_backend.pooling.dto.response.TransportPoolDetailsResponse;
import com.haven.haven_backend.pooling.entity.Pool;
import com.haven.haven_backend.pooling.entity.TransportPoolDetails;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface PoolMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "externalId", ignore = true)
    @Mapping(target = "ownerId", ignore = true)
    @Mapping(target = "filledSeats", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "version", ignore = true)
    Pool toPool(CreatePoolRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "poolId", ignore = true)
    @Mapping(target = "targetWaypointId", ignore = true)
    TransportPoolDetails toTransportDetails(CreatePoolRequest request);

    @Mapping(target = "customPickupLocation", source = "details.customPickupLocation")
    @Mapping(target = "vehicleCategory", source = "details.vehicleCategory")
    @Mapping(target = "departureTime", source = "details.departureTime")
    @Mapping(target = "targetWaypointId", source = "waypoint.externalId")
    @Mapping(target = "targetWaypointName", source = "waypoint.locationName")
    @Mapping(target = "targetDestinationName", source = "details.targetDestinationName")
    TransportPoolDetailsResponse toTransportDetailsResponse(
            TransportPoolDetails details,
            Waypoint waypoint
    );
}