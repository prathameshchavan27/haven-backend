package com.haven.haven_backend.itinerary.service.impl;

import com.haven.haven_backend.common.enums.Visibility;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.identity.entity.User;
import com.haven.haven_backend.identity.repository.UserRepository;
import com.haven.haven_backend.itinerary.dto.request.ItineraryRequest;
import com.haven.haven_backend.itinerary.dto.request.WaypointRequest;
import com.haven.haven_backend.itinerary.dto.response.ItineraryDayResponse;
import com.haven.haven_backend.itinerary.dto.response.ItineraryDetailsResponse;
import com.haven.haven_backend.itinerary.dto.response.ItineraryResponse;
import com.haven.haven_backend.itinerary.dto.response.WaypointResponse;
import com.haven.haven_backend.itinerary.entity.Itinerary;
import com.haven.haven_backend.itinerary.entity.ItineraryDay;
import com.haven.haven_backend.itinerary.entity.Waypoint;
import com.haven.haven_backend.itinerary.mapper.ItineraryMapper;
import com.haven.haven_backend.itinerary.repository.ItineraryDayRepository;
import com.haven.haven_backend.itinerary.repository.ItineraryRepository;
import com.haven.haven_backend.itinerary.repository.WaypointRepository;
import com.haven.haven_backend.itinerary.service.ItineraryService;
import com.haven.haven_backend.masterdata.entity.State;
import com.haven.haven_backend.masterdata.repository.StateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import static java.rmi.server.LogStream.log;
import static org.modelmapper.Converters.Collection.map;

@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class ItineraryServiceImpl implements ItineraryService {
    private final UserRepository userRepository;
    private final ItineraryRepository itineraryRepository;
    private final ItineraryDayRepository itineraryDayRepository;
    private final WaypointRepository waypointRepository;
    private final ItineraryMapper itineraryMapper;
    private final StateRepository stateRepository;

    public User getUser(UUID userExternalId){
        User u = userRepository.findByExternalId(userExternalId)
                .orElseThrow(() -> new ResourceNotFoundException("USER","User not found with id: "+userExternalId));
        return u;
    }

    // Anonymous callers are allowed on GET /v1/itineraries/**, so the principal may not be a User.
    // JwtAuthFilter already loads the User from the DB, so its id can be used without another lookup.
    private Long currentUserIdOrNull() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof User p) {
            return p.getId();
        }
        return null;
    }

    private boolean canView(Itinerary itinerary, Long viewerId) {
        return itinerary.getVisibility() == Visibility.PUBLIC
                || Objects.equals(itinerary.getCreatorId(), viewerId);
    }

    // Respond 404 rather than 403 so private itineraries are indistinguishable from missing ones
    private void assertCanView(Itinerary itinerary) {
        if (!canView(itinerary, currentUserIdOrNull())) {
            throw new ResourceNotFoundException("ITINERARY", "Trip not found");
        }
    }

    @Override
    public ItineraryResponse create(ItineraryRequest request) {
        User u = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User user = getUser(u.getExternalId());

        State s = request.stateId()!=null ? stateRepository.findById(request.stateId())
                .orElseThrow(() -> new ResourceNotFoundException("STATE", "State not found with id: "+request.stateId())) : null;

        Itinerary i = Itinerary.builder()
                .creatorId(u.getId())
                .title(request.title())
                .description(request.description())
                .visibility(request.visibility())
                .state(s)
                .build();

        i = itineraryRepository.save(i);
        log.info("Itinerary created: itineraryId={}, visibility={}", i.getExternalId(), i.getVisibility());

        // 💡 Fix 2: Explicitly construct your response DTO instead of relying on ModelMapper
        return itineraryMapper.toItineraryResponse(i,user.getExternalId());
    }

    @Override
    public String addItineraryDay(UUID itineraryExternalId) {

        User u = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User user = getUser(u.getExternalId());

        Itinerary i = itineraryRepository.findByExternalId(itineraryExternalId)
                .orElseThrow(() -> new ResourceNotFoundException("ITINERARY", "No itinerary found with id: "+itineraryExternalId));

        if(!Objects.equals(i.getCreatorId(), user.getId())){
            throw new ResourceNotFoundException("ITINERARY", "User is not the creator of the itinerary");
        }

        int existingDayCount = itineraryDayRepository.countByItineraryId(i.getId());

        ItineraryDay day = ItineraryDay.builder()
                .itinerary(i)
                .dayNumber(existingDayCount+1)
                .build();

        day = itineraryDayRepository.save(day);
        log.info("Day added: itineraryId={}, dayNumber={}", i.getExternalId(), existingDayCount + 1);
        return "Day added to Itinerary";
    }

    @Override
    public ItineraryDetailsResponse getItineraryDetails(UUID itineraryExternalId) {
        Itinerary itinerary = itineraryRepository.findByExternalIdWithDetails(itineraryExternalId)
                .orElseThrow(() -> new ResourceNotFoundException("ITINERARY", "Trip not found"));

        assertCanView(itinerary);

        User creator = userRepository.findById(itinerary.getCreatorId())
                .orElseThrow(() -> new ResourceNotFoundException("USER", "User not found"));

        return itineraryMapper.toItineraryDetailsResponse(itinerary,creator.getExternalId(),itinerary.getSourceItineraryId()!=null? true:false);
    }

    @Override
    public String addWaypoint(UUID itineraryDayExternalId, WaypointRequest request) {
        ItineraryDay day = itineraryDayRepository.findByExternalId(itineraryDayExternalId)
                .orElseThrow(() -> new ResourceNotFoundException("ITINERARY_DAY", "Itinerary day not found with id: "+itineraryDayExternalId));

        User u = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User user = getUser(u.getExternalId());

        if(!Objects.equals(day.getItinerary().getCreatorId(), user.getId())){
            throw new ResourceNotFoundException("ITINERARY_DAY", "User is not the creator of the itinerary day");
        }

        Waypoint w = Waypoint.builder()
                .itineraryDay(day)
                .locationName(request.locationName())
                .mapUrl(request.mapUrl())
                .sequencePosition(request.sequencePosition())
                .timeWindow(request.timeWindow())
                .city(request.city())
                .state(day.getItinerary().getState())
                .activityNotes(request.activityNotes())
                .build();

        w = waypointRepository.save(w);

        day.getWaypoints().add(w);
        itineraryDayRepository.save(day);
        log.info("Waypoint added: dayId={}, waypointId={}, position={}", day.getExternalId(), w.getExternalId(), w.getSequencePosition());

        return "Waypoint added to day";
    }

    @Override
    public ItineraryResponse update(UUID itineraryExternalId, ItineraryRequest request) {
        Itinerary i = itineraryRepository.findByExternalId(itineraryExternalId)
                .orElseThrow(() -> new ResourceNotFoundException("ITINERARY", "No itinerary found with id: "+itineraryExternalId));

        User u = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User user = getUser(u.getExternalId());

        if(!Objects.equals(i.getCreatorId(), user.getId())){
            throw new ResourceNotFoundException("ITINERARY", "User is not the creator of the itinerary");
        }

        if(request.title() != null)
            i.setTitle(request.title());
        if(request.description() != null)
            i.setDescription(request.description());
        if(request.visibility() != null)
            i.setVisibility(request.visibility());
        if(request.stateId() != null) {
            State s = stateRepository.findById(request.stateId())
                    .orElseThrow(() -> new ResourceNotFoundException("STATE", "State not found with id: "+request.stateId()));
            i.setState(s);
        }

        itineraryRepository.save(i);
        log.info("Itinerary updated: itineraryId={}", i.getExternalId());
        return itineraryMapper.toItineraryResponse(i,user.getExternalId());
    }

    @Override
    public String updateWaypoint(UUID waypointExternalId, WaypointRequest request) {
        Waypoint w = waypointRepository.findByExternalId(waypointExternalId)
                .orElseThrow(() -> new ResourceNotFoundException("WAYPOINT", "Waypoint not found with id: "+waypointExternalId));

        User u = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User user = getUser(u.getExternalId());

        if(!Objects.equals(w.getItineraryDay().getItinerary().getCreatorId(), user.getId())){
            throw new ResourceNotFoundException("WAYPOINT", "User is not the creator of the itinerary day");
        }

        if(request.locationName() != null)
            w.setLocationName(request.locationName());
        if(request.mapUrl() != null)
            w.setMapUrl(request.mapUrl());
        if(request.sequencePosition() != null)
            w.setSequencePosition(request.sequencePosition());
        if(request.timeWindow() != null)
            w.setTimeWindow(request.timeWindow());
        if(request.city() != null)
            w.setCity(request.city());
        if(request.activityNotes() != null)
            w.setActivityNotes(request.activityNotes());

        waypointRepository.save(w);
        log.info("Waypoint updated: waypointId={}", w.getExternalId());
        return "Waypoint updated";
    }

    @Override
    public String deleteWaypoint(UUID waypointExternalId) {
        Waypoint w = waypointRepository.findByExternalId(waypointExternalId)
                .orElseThrow(() -> new ResourceNotFoundException("WAYPOINT", "Waypoint not found with id: "+waypointExternalId));

        User u = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User user = getUser(u.getExternalId());

        if(!Objects.equals(w.getItineraryDay().getItinerary().getCreatorId(), user.getId())){
            throw new ResourceNotFoundException("WAYPOINT", "User is not the creator of the itinerary");
        }

        waypointRepository.delete(w);
        log.info("Waypoint deleted: waypointId={}", w.getExternalId());

        return "Waypoint deleted";
    }

    @Override
    public String deleteItineraryDay(UUID itineraryDayExternalId)   {
        ItineraryDay day = itineraryDayRepository.findByExternalId(itineraryDayExternalId)
                .orElseThrow(() -> new ResourceNotFoundException("ITINERARY_DAY", "Itinerary day not found with id: "+itineraryDayExternalId));

        User u = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User user = getUser(u.getExternalId());

        if(!Objects.equals(day.getItinerary().getCreatorId(), user.getId())){
            throw new ResourceNotFoundException("ITINERARY_DAY", "User is not the creator of the itinerary");
        }

        itineraryDayRepository.delete(day);
        log.info("Day deleted: itineraryId={}, dayId={}, dayNumber={}",
                day.getItinerary().getExternalId(), day.getExternalId(), day.getDayNumber());
        return "Itinerary day deleted";
    }

    @Override
    public ItineraryDetailsResponse cloneItinerary(UUID itineraryExternalId) {
        Itinerary itinerary = itineraryRepository.findByExternalIdWithDetails(itineraryExternalId)
                .orElseThrow(() -> new ResourceNotFoundException("ITINERARY", "Trip not found"));

        assertCanView(itinerary);

        User u = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        User user = getUser(u.getExternalId());

        Itinerary clonedItinerary = Itinerary.builder()
                .creatorId(user.getId())
                .title(itinerary.getTitle() + " (Clone)")
                .description(itinerary.getDescription())
                .visibility(itinerary.getVisibility())
                .state(itinerary.getState())
                .build();

        clonedItinerary = itineraryRepository.save(clonedItinerary);

        for(ItineraryDay day : itinerary.getDays()) {
            ItineraryDay clonedDay = ItineraryDay.builder()
                    .itinerary(clonedItinerary)
                    .dayNumber(day.getDayNumber())
                    .build();

            for(Waypoint waypoint : day.getWaypoints()) {
                Waypoint clonedWaypoint = Waypoint.builder()
                        .itineraryDay(clonedDay)
                        .locationName(waypoint.getLocationName())
                        .mapUrl(waypoint.getMapUrl())
                        .sequencePosition(waypoint.getSequencePosition())
                        .timeWindow(waypoint.getTimeWindow())
                        .city(waypoint.getCity())
                        .state(waypoint.getState())
                        .activityNotes(waypoint.getActivityNotes())
                        .build();
                clonedDay.getWaypoints().add(clonedWaypoint);
            }
            clonedItinerary.getDays().add(clonedDay);
        }

        itinerary.setTotalClonesCount(itinerary.getTotalClonesCount() + 1);

        clonedItinerary.setSourceItineraryId(itinerary.getId());
        itineraryRepository.save(itinerary);
        clonedItinerary = itineraryRepository.save(clonedItinerary);
        log.info("Itinerary cloned: sourceId={}, cloneId={}, days={}",
                itinerary.getExternalId(), clonedItinerary.getExternalId(), clonedItinerary.getDays().size());

        return itineraryMapper.toItineraryDetailsResponse(clonedItinerary,user.getExternalId(), true);
    }

    @Override
    public List<ItineraryResponse> getAllItineraries() {
        List<Itinerary> itineraries = itineraryRepository.findAll();

        // 💡 1. Fetch the generic authentication token container
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        Long id = 0L; // Default to 0 if they are not logged in

        // 💡 2. Safe check: Only try to load the profile if the principal is actually your custom User object
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof User authenticatedPrincipal) {

            User user = getUser(authenticatedPrincipal.getExternalId());
            if (user != null) {
                id = user.getId();
            }
        }

        final Long finalId = id;

        // 3. Your exact stream filtering logic remains unchanged and completely safe now!
        List<ItineraryResponse> itineraryResponses = itineraries.stream()
                .filter(itinerary -> itinerary.getVisibility().equals(Visibility.PUBLIC) || itinerary.getCreatorId().equals(finalId))
                .map(itinerary -> {
                    UUID creatorExternalId = userRepository.findById(itinerary.getCreatorId())
                            .map(User::getExternalId)
                            .orElse(null);
                    return itineraryMapper.toItineraryResponse(itinerary, creatorExternalId);
                })
                .collect(Collectors.toList());

        return itineraryResponses;
    }

    @Override
    public List<ItineraryResponse> getItinerariesByState(Integer stateId) {
        State s = stateRepository.findById(stateId).orElseThrow(() -> new ResourceNotFoundException("STATE","No state found"));
        List<Itinerary> itineraries = itineraryRepository.findByState(s).orElseThrow(() -> new ResourceNotFoundException("ITINERARY", "No itinerary found for state "+s.getName()));
        Long viewerId = currentUserIdOrNull();
        List<ItineraryResponse> itineraryResponses = itineraries.stream()
                .filter(itinerary -> canView(itinerary, viewerId))
                .map(itinerary -> {
                     UUID creatorExternalId = userRepository.findById(itinerary.getCreatorId())
                        .map(User::getExternalId)
                        .orElse(null);
                     return itineraryMapper.toItineraryResponse(itinerary, creatorExternalId);
                }).collect(Collectors.toList());
        return itineraryResponses;
    }

    @Override
    public List<WaypointResponse> getWaypointsByState(Integer stateId) {
        State s = stateRepository.findById(stateId).orElseThrow(() -> new ResourceNotFoundException("STATE","No state found"));
        List<Waypoint> waypoints = waypointRepository.findVisibleByState(s, currentUserIdOrNull()).orElseThrow(() -> new ResourceNotFoundException("WAYPOINT", "waypoints not found for state "+s.getName()));
        List<WaypointResponse> waypointResponses = waypoints.stream()
                .map(waypoint -> itineraryMapper.toWaypointResponse(waypoint))
                .collect(Collectors.toList());
        return waypointResponses;
    }


}
