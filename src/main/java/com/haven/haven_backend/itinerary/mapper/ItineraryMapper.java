package com.haven.haven_backend.itinerary.mapper;

import com.haven.haven_backend.itinerary.dto.response.ItineraryDayResponse;
import com.haven.haven_backend.itinerary.dto.response.ItineraryDetailsResponse;
import com.haven.haven_backend.itinerary.dto.response.ItineraryResponse;
import com.haven.haven_backend.itinerary.dto.response.WaypointResponse;
import com.haven.haven_backend.itinerary.entity.Itinerary;
import com.haven.haven_backend.itinerary.entity.ItineraryDay;
import com.haven.haven_backend.itinerary.entity.Waypoint;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import java.util.UUID;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface ItineraryMapper {

    // 1. Mapping from different sources (Itinerary entity + direct UUID parameter)
    @Mapping(target = "itineraryExternalId", source = "itinerary.externalId")
    @Mapping(target = "title", source = "itinerary.title")
    @Mapping(target = "description", source = "itinerary.description")
    @Mapping(target = "creatorExternalId", source = "userId")
    ItineraryResponse toItineraryResponse(Itinerary itinerary, UUID userId);

    // 2. Map the root complex structure
    // MapStruct automatically detects that it needs to map a List<ItineraryDay>
    // to a List<ItineraryDayResponse> and will use the method below.
    ItineraryDetailsResponse toItineraryDetailsResponse(Itinerary itinerary, UUID creatorExternalId, boolean cloned);

    // 3. Map the Day segment
    ItineraryDayResponse toItineraryDayResponse(ItineraryDay day);

    // 4. Map the Waypoint segment (handles your Map<String, Object> activityNotes perfectly)
    WaypointResponse toWaypointResponse(Waypoint waypoint);
}