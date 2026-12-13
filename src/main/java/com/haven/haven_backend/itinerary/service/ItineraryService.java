package com.haven.haven_backend.itinerary.service;

import com.haven.haven_backend.itinerary.dto.request.ItineraryRequest;
import com.haven.haven_backend.itinerary.dto.request.WaypointRequest;
import com.haven.haven_backend.itinerary.dto.response.ItineraryDetailsResponse;
import com.haven.haven_backend.itinerary.dto.response.ItineraryResponse;
import com.haven.haven_backend.itinerary.dto.response.WaypointResponse;

import java.util.List;
import java.util.UUID;

public interface ItineraryService {
    ItineraryResponse create(ItineraryRequest request);

    String addItineraryDay(UUID itineraryId);

    ItineraryDetailsResponse getItineraryDetails(UUID itineraryExternalId);

    String addWaypoint(UUID itineraryDayExternalId, WaypointRequest request);

    ItineraryResponse update(UUID itineraryExternalId, ItineraryRequest request);

    String updateWaypoint(UUID waypointExternalId, WaypointRequest request);

    String deleteWaypoint(UUID waypointExternalId);

    String deleteItineraryDay(UUID itineraryDayExternalId);

    ItineraryDetailsResponse cloneItinerary(UUID itineraryExternalId);

    List<ItineraryResponse> getAllItineraries();

    List<ItineraryResponse> getItinerariesByState(Integer stateId);

    List<WaypointResponse> getWaypointsByState(Integer stateId);
}
