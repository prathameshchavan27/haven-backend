package com.haven.haven_backend.itinerary.controller;

import com.haven.haven_backend.itinerary.dto.request.ItineraryRequest;
import com.haven.haven_backend.itinerary.dto.request.WaypointRequest;
import com.haven.haven_backend.itinerary.dto.response.ItineraryDetailsResponse;
import com.haven.haven_backend.itinerary.dto.response.ItineraryResponse;
import com.haven.haven_backend.itinerary.dto.response.WaypointResponse;
import com.haven.haven_backend.itinerary.service.ItineraryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;


@RestController
@RequestMapping("/v1/itineraries")
@RequiredArgsConstructor
public class ItineraryController {
    private final ItineraryService itineraryService;

    private final UUID userId = UUID.fromString("dfd27afe-c582-4dcc-8fe8-933ab35ca928");

    @PostMapping
    public ResponseEntity<ItineraryResponse> create(@Valid @RequestBody ItineraryRequest request){
        return ResponseEntity.status(HttpStatus.CREATED).body(itineraryService.create(request));
    }

    @GetMapping
    public ResponseEntity<List<ItineraryResponse>> getAllItineraries(){
        return ResponseEntity.status(HttpStatus.OK).body(itineraryService.getAllItineraries());
    }

    @GetMapping("/state/{stateId}")
    public ResponseEntity<List<ItineraryResponse>> getItinerariesByState(@PathVariable Integer stateId){
        return ResponseEntity.status(HttpStatus.OK).body(itineraryService.getItinerariesByState(stateId));
    }

    @PatchMapping("/{itineraryExternalId}")
    public ResponseEntity<ItineraryResponse> update(@PathVariable UUID itineraryExternalId,@Valid @RequestBody ItineraryRequest request){
        return ResponseEntity.status(HttpStatus.OK).body(itineraryService.update(itineraryExternalId,request));
    }

    @GetMapping("/{itineraryExternalId}")
    public ResponseEntity<ItineraryDetailsResponse> getItinerary(@PathVariable UUID itineraryExternalId){
        return ResponseEntity.status(HttpStatus.OK).body(itineraryService.getItineraryDetails(itineraryExternalId));
    }

    @PostMapping("/{itineraryExternalId}/days")
    public ResponseEntity<String> addDay(@PathVariable UUID itineraryExternalId){
        return ResponseEntity.status(HttpStatus.CREATED).body(itineraryService.addItineraryDay(itineraryExternalId));
    }

    @DeleteMapping("/days/{itineraryDayExternalId}")
    public ResponseEntity<String> deleteDay(@PathVariable UUID itineraryDayExternalId){
        return ResponseEntity.status(HttpStatus.OK).body(itineraryService.deleteItineraryDay(itineraryDayExternalId));
    }

    @PostMapping("/days/{itineraryDayExternalId}/waypoints")
    public ResponseEntity<String> addWaypoint(@PathVariable UUID itineraryDayExternalId, @Valid @RequestBody WaypointRequest request){
        return ResponseEntity.status(HttpStatus.CREATED).body(itineraryService.addWaypoint(itineraryDayExternalId, request));
    }

    @PatchMapping("/days/waypoints/{waypointExternalId}")
    public ResponseEntity<String> updateWaypoint(@PathVariable UUID waypointExternalId, @Valid @RequestBody WaypointRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body(itineraryService.updateWaypoint(waypointExternalId, request));
    }

    @DeleteMapping("/days/waypoints/{waypointExternalId}")
    public ResponseEntity<String> deleteWaypoint(@PathVariable UUID waypointExternalId) {
        return ResponseEntity.status(HttpStatus.OK).body(itineraryService.deleteWaypoint(waypointExternalId));
    }

    @GetMapping("/waypoints/state/{stateId}")
    public ResponseEntity<List<WaypointResponse>> getWaypointsByState(@PathVariable Integer stateId){
        return ResponseEntity.status(HttpStatus.OK).body(itineraryService.getWaypointsByState(stateId));
    }

    @PostMapping("{itineraryExternalId}/clone")
    public ResponseEntity<ItineraryDetailsResponse> cloneItinerary(@PathVariable UUID itineraryExternalId) {
        ItineraryDetailsResponse clonedItinerary = itineraryService.cloneItinerary(itineraryExternalId);
        return ResponseEntity.status(HttpStatus.CREATED).body(clonedItinerary);
    }
}
