package com.haven.haven_backend.itinerary.service.impl;

import com.haven.haven_backend.common.enums.Visibility;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.identity.entity.User;
import com.haven.haven_backend.identity.repository.UserRepository;
import com.haven.haven_backend.itinerary.dto.request.ItineraryRequest;
import com.haven.haven_backend.itinerary.dto.request.WaypointRequest;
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
import com.haven.haven_backend.masterdata.entity.State;
import com.haven.haven_backend.masterdata.repository.StateRepository;
import com.haven.haven_backend.support.TestSecurity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ItineraryServiceImplTest {

    @Mock private UserRepository userRepository;
    @Mock private ItineraryRepository itineraryRepository;
    @Mock private ItineraryDayRepository itineraryDayRepository;
    @Mock private WaypointRepository waypointRepository;
    @Mock private ItineraryMapper itineraryMapper;
    @Mock private StateRepository stateRepository;

    @InjectMocks
    private ItineraryServiceImpl service;

    private static final long CREATOR_ID = 7L;

    private final UUID creatorExternalId = UUID.randomUUID();
    private final UUID itineraryExternalId = UUID.randomUUID();
    private final UUID dayExternalId = UUID.randomUUID();
    private final UUID waypointExternalId = UUID.randomUUID();
    private final State goa = State.builder().id(3).name("Goa").build();

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    private User signInAs(long id) {
        User user = TestSecurity.user(id, UUID.randomUUID());
        TestSecurity.authenticateAs(user);
        when(userRepository.findByExternalId(user.getExternalId())).thenReturn(Optional.of(user));
        return user;
    }

    private User signInAsCreator() {
        User creator = TestSecurity.user(CREATOR_ID, creatorExternalId);
        TestSecurity.authenticateAs(creator);
        when(userRepository.findByExternalId(creatorExternalId)).thenReturn(Optional.of(creator));
        return creator;
    }

    private Itinerary itinerary() {
        return Itinerary.builder()
                .id(100L)
                .externalId(itineraryExternalId)
                .creatorId(CREATOR_ID)
                .title("Goa trip")
                .description("Beaches")
                .visibility(Visibility.PUBLIC)
                .state(goa)
                .build();
    }

    private ItineraryDay day(Itinerary itinerary) {
        return ItineraryDay.builder().id(200L).externalId(dayExternalId).itinerary(itinerary).dayNumber(1).build();
    }

    private Waypoint waypoint(ItineraryDay day) {
        return Waypoint.builder()
                .id(300L)
                .externalId(waypointExternalId)
                .itineraryDay(day)
                .locationName("Baga")
                .city("Calangute")
                .sequencePosition(1)
                .build();
    }

    @Nested
    class Create {

        @Test
        void createsItineraryForCurrentUserWithState() {
            signInAsCreator();
            when(stateRepository.findById(3)).thenReturn(Optional.of(goa));
            when(itineraryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            ItineraryResponse mapped = new ItineraryResponse(itineraryExternalId, "Goa trip", "Beaches", Visibility.PUBLIC, creatorExternalId);
            when(itineraryMapper.toItineraryResponse(any(), eq(creatorExternalId))).thenReturn(mapped);

            ItineraryResponse response = service.create(new ItineraryRequest("Goa trip", "Beaches", Visibility.PUBLIC, 3));

            ArgumentCaptor<Itinerary> saved = ArgumentCaptor.forClass(Itinerary.class);
            verify(itineraryRepository).save(saved.capture());
            assertThat(saved.getValue().getCreatorId()).isEqualTo(CREATOR_ID);
            assertThat(saved.getValue().getState()).isSameAs(goa);
            assertThat(response).isSameAs(mapped);
        }

        @Test
        void stateIsOptional() {
            signInAsCreator();
            when(itineraryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.create(new ItineraryRequest("Trip", null, Visibility.PRIVATE, null));

            ArgumentCaptor<Itinerary> saved = ArgumentCaptor.forClass(Itinerary.class);
            verify(itineraryRepository).save(saved.capture());
            assertThat(saved.getValue().getState()).isNull();
        }

        @Test
        void unknownStateIsNotFound() {
            signInAsCreator();
            when(stateRepository.findById(99)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.create(new ItineraryRequest("Trip", null, Visibility.PUBLIC, 99)))
                    .isInstanceOf(ResourceNotFoundException.class);
            verify(itineraryRepository, never()).save(any());
        }

        @Test
        void unknownUserIsNotFound() {
            User ghost = TestSecurity.user(1L, UUID.randomUUID());
            TestSecurity.authenticateAs(ghost);
            when(userRepository.findByExternalId(ghost.getExternalId())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.create(new ItineraryRequest("Trip", null, Visibility.PUBLIC, null)))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .extracting("resourceName").isEqualTo("USER");
        }
    }

    @Nested
    class Days {

        @Test
        void addDayNumbersItAfterExistingDays() {
            signInAsCreator();
            when(itineraryRepository.findByExternalId(itineraryExternalId)).thenReturn(Optional.of(itinerary()));
            when(itineraryDayRepository.countByItineraryId(100L)).thenReturn(2);

            assertThat(service.addItineraryDay(itineraryExternalId)).isEqualTo("Day added to Itinerary");

            ArgumentCaptor<ItineraryDay> saved = ArgumentCaptor.forClass(ItineraryDay.class);
            verify(itineraryDayRepository).save(saved.capture());
            assertThat(saved.getValue().getDayNumber()).isEqualTo(3);
        }

        @Test
        void nonCreatorCannotAddDay() {
            signInAs(8L);
            when(itineraryRepository.findByExternalId(itineraryExternalId)).thenReturn(Optional.of(itinerary()));

            assertThatThrownBy(() -> service.addItineraryDay(itineraryExternalId))
                    .isInstanceOf(ResourceNotFoundException.class);
            verify(itineraryDayRepository, never()).save(any());
        }

        @Test
        void creatorWithLargeIdCanAddDay() {
            User creator = TestSecurity.user(1000L, creatorExternalId);
            TestSecurity.authenticateAs(creator);
            when(userRepository.findByExternalId(creatorExternalId)).thenReturn(Optional.of(creator));
            Itinerary itinerary = itinerary();
            itinerary.setCreatorId(Long.valueOf(1000L));
            when(itineraryRepository.findByExternalId(itineraryExternalId)).thenReturn(Optional.of(itinerary));

            assertThat(service.addItineraryDay(itineraryExternalId)).isEqualTo("Day added to Itinerary");
        }

        @Test
        void addDayToUnknownItineraryIsNotFound() {
            signInAsCreator();
            when(itineraryRepository.findByExternalId(itineraryExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.addItineraryDay(itineraryExternalId))
                    .isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        void creatorDeletesDay() {
            signInAsCreator();
            ItineraryDay day = day(itinerary());
            when(itineraryDayRepository.findByExternalId(dayExternalId)).thenReturn(Optional.of(day));

            assertThat(service.deleteItineraryDay(dayExternalId)).isEqualTo("Itinerary day deleted");
            verify(itineraryDayRepository).delete(day);
        }

        @Test
        void nonCreatorCannotDeleteDay() {
            signInAs(8L);
            when(itineraryDayRepository.findByExternalId(dayExternalId)).thenReturn(Optional.of(day(itinerary())));

            assertThatThrownBy(() -> service.deleteItineraryDay(dayExternalId))
                    .isInstanceOf(ResourceNotFoundException.class);
            verify(itineraryDayRepository, never()).delete(any());
        }

        @Test
        void deleteUnknownDayIsNotFound() {
            when(itineraryDayRepository.findByExternalId(dayExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.deleteItineraryDay(dayExternalId))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }

    @Nested
    class Waypoints {

        private final WaypointRequest request = new WaypointRequest(
                "Baga", "https://maps/baga", 2, "Calangute", null, "09:00-11:00", Map.of("note", "sunrise"));

        @Test
        void creatorAddsWaypointWhichInheritsItineraryState() {
            signInAsCreator();
            ItineraryDay day = day(itinerary());
            when(itineraryDayRepository.findByExternalId(dayExternalId)).thenReturn(Optional.of(day));
            when(waypointRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            assertThat(service.addWaypoint(dayExternalId, request)).isEqualTo("Waypoint added to day");

            ArgumentCaptor<Waypoint> saved = ArgumentCaptor.forClass(Waypoint.class);
            verify(waypointRepository).save(saved.capture());
            assertThat(saved.getValue().getLocationName()).isEqualTo("Baga");
            assertThat(saved.getValue().getSequencePosition()).isEqualTo(2);
            assertThat(saved.getValue().getState()).isSameAs(goa);
            assertThat(day.getWaypoints()).containsExactly(saved.getValue());
        }

        @Test
        void nonCreatorCannotAddWaypoint() {
            signInAs(8L);
            when(itineraryDayRepository.findByExternalId(dayExternalId)).thenReturn(Optional.of(day(itinerary())));

            assertThatThrownBy(() -> service.addWaypoint(dayExternalId, request))
                    .isInstanceOf(ResourceNotFoundException.class);
            verify(waypointRepository, never()).save(any());
        }

        @Test
        void addWaypointToUnknownDayIsNotFound() {
            when(itineraryDayRepository.findByExternalId(dayExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.addWaypoint(dayExternalId, request))
                    .isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        void updateChangesOnlyProvidedFields() {
            signInAsCreator();
            Waypoint waypoint = waypoint(day(itinerary()));
            when(waypointRepository.findByExternalId(waypointExternalId)).thenReturn(Optional.of(waypoint));

            service.updateWaypoint(waypointExternalId,
                    new WaypointRequest(null, null, 5, null, null, "noon", null));

            assertThat(waypoint.getLocationName()).isEqualTo("Baga");
            assertThat(waypoint.getCity()).isEqualTo("Calangute");
            assertThat(waypoint.getSequencePosition()).isEqualTo(5);
            assertThat(waypoint.getTimeWindow()).isEqualTo("noon");
            verify(waypointRepository).save(waypoint);
        }

        @Test
        void updateWithAllFields() {
            signInAsCreator();
            Waypoint waypoint = waypoint(day(itinerary()));
            when(waypointRepository.findByExternalId(waypointExternalId)).thenReturn(Optional.of(waypoint));

            service.updateWaypoint(waypointExternalId, request);

            assertThat(waypoint.getMapUrl()).isEqualTo("https://maps/baga");
            assertThat(waypoint.getActivityNotes()).containsEntry("note", "sunrise");
        }

        @Test
        void nonCreatorCannotUpdateWaypoint() {
            signInAs(8L);
            when(waypointRepository.findByExternalId(waypointExternalId))
                    .thenReturn(Optional.of(waypoint(day(itinerary()))));

            assertThatThrownBy(() -> service.updateWaypoint(waypointExternalId, request))
                    .isInstanceOf(ResourceNotFoundException.class);
            verify(waypointRepository, never()).save(any());
        }

        @Test
        void creatorDeletesWaypoint() {
            signInAsCreator();
            Waypoint waypoint = waypoint(day(itinerary()));
            when(waypointRepository.findByExternalId(waypointExternalId)).thenReturn(Optional.of(waypoint));

            assertThat(service.deleteWaypoint(waypointExternalId)).isEqualTo("Waypoint deleted");
            verify(waypointRepository).delete(waypoint);
        }

        @Test
        void nonCreatorCannotDeleteWaypoint() {
            signInAs(8L);
            when(waypointRepository.findByExternalId(waypointExternalId))
                    .thenReturn(Optional.of(waypoint(day(itinerary()))));

            assertThatThrownBy(() -> service.deleteWaypoint(waypointExternalId))
                    .isInstanceOf(ResourceNotFoundException.class);
            verify(waypointRepository, never()).delete(any());
        }

        @Test
        void unknownWaypointIsNotFound() {
            when(waypointRepository.findByExternalId(waypointExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.deleteWaypoint(waypointExternalId))
                    .isInstanceOf(ResourceNotFoundException.class);
            assertThatThrownBy(() -> service.updateWaypoint(waypointExternalId, request))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }

    @Nested
    class Update {

        @Test
        void creatorUpdatesProvidedFields() {
            signInAsCreator();
            Itinerary itinerary = itinerary();
            State kerala = State.builder().id(4).name("Kerala").build();
            when(itineraryRepository.findByExternalId(itineraryExternalId)).thenReturn(Optional.of(itinerary));
            when(stateRepository.findById(4)).thenReturn(Optional.of(kerala));

            service.update(itineraryExternalId, new ItineraryRequest("New title", null, Visibility.PRIVATE, 4));

            assertThat(itinerary.getTitle()).isEqualTo("New title");
            assertThat(itinerary.getDescription()).isEqualTo("Beaches");
            assertThat(itinerary.getVisibility()).isEqualTo(Visibility.PRIVATE);
            assertThat(itinerary.getState()).isSameAs(kerala);
            verify(itineraryRepository).save(itinerary);
        }

        @Test
        void updatesDescriptionOnly() {
            signInAsCreator();
            Itinerary itinerary = itinerary();
            when(itineraryRepository.findByExternalId(itineraryExternalId)).thenReturn(Optional.of(itinerary));

            service.update(itineraryExternalId, new ItineraryRequest(null, "Hills", null, null));

            assertThat(itinerary.getTitle()).isEqualTo("Goa trip");
            assertThat(itinerary.getDescription()).isEqualTo("Hills");
            assertThat(itinerary.getState()).isSameAs(goa);
        }

        @Test
        void nonCreatorCannotUpdate() {
            signInAs(8L);
            when(itineraryRepository.findByExternalId(itineraryExternalId)).thenReturn(Optional.of(itinerary()));

            assertThatThrownBy(() -> service.update(itineraryExternalId, new ItineraryRequest("x", null, null, null)))
                    .isInstanceOf(ResourceNotFoundException.class);
            verify(itineraryRepository, never()).save(any());
        }

        @Test
        void unknownStateIsNotFound() {
            signInAsCreator();
            when(itineraryRepository.findByExternalId(itineraryExternalId)).thenReturn(Optional.of(itinerary()));
            when(stateRepository.findById(99)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.update(itineraryExternalId, new ItineraryRequest(null, null, null, 99)))
                    .isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        void unknownItineraryIsNotFound() {
            when(itineraryRepository.findByExternalId(itineraryExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.update(itineraryExternalId, new ItineraryRequest(null, null, null, null)))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }

    @Nested
    class Details {

        @Test
        void originalItineraryIsNotMarkedCloned() {
            Itinerary itinerary = itinerary();
            User creator = TestSecurity.user(CREATOR_ID, creatorExternalId);
            when(itineraryRepository.findByExternalIdWithDetails(itineraryExternalId)).thenReturn(Optional.of(itinerary));
            when(userRepository.findById(CREATOR_ID)).thenReturn(Optional.of(creator));

            service.getItineraryDetails(itineraryExternalId);

            verify(itineraryMapper).toItineraryDetailsResponse(itinerary, creatorExternalId, false);
        }

        @Test
        void clonedItineraryIsMarkedCloned() {
            Itinerary itinerary = itinerary();
            itinerary.setSourceItineraryId(50L);
            when(itineraryRepository.findByExternalIdWithDetails(itineraryExternalId)).thenReturn(Optional.of(itinerary));
            when(userRepository.findById(CREATOR_ID)).thenReturn(Optional.of(TestSecurity.user(CREATOR_ID, creatorExternalId)));

            service.getItineraryDetails(itineraryExternalId);

            verify(itineraryMapper).toItineraryDetailsResponse(itinerary, creatorExternalId, true);
        }

        @Test
        void unknownItineraryIsNotFound() {
            when(itineraryRepository.findByExternalIdWithDetails(itineraryExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getItineraryDetails(itineraryExternalId))
                    .isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        void missingCreatorIsNotFound() {
            when(itineraryRepository.findByExternalIdWithDetails(itineraryExternalId)).thenReturn(Optional.of(itinerary()));
            when(userRepository.findById(CREATOR_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getItineraryDetails(itineraryExternalId))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .extracting("resourceName").isEqualTo("USER");
        }

        @Test
        void creatorCanViewOwnPrivateItinerary() {
            TestSecurity.authenticateAs(TestSecurity.user(CREATOR_ID, creatorExternalId));
            Itinerary itinerary = itinerary();
            itinerary.setVisibility(Visibility.PRIVATE);
            when(itineraryRepository.findByExternalIdWithDetails(itineraryExternalId)).thenReturn(Optional.of(itinerary));
            when(userRepository.findById(CREATOR_ID)).thenReturn(Optional.of(TestSecurity.user(CREATOR_ID, creatorExternalId)));

            service.getItineraryDetails(itineraryExternalId);

            verify(itineraryMapper).toItineraryDetailsResponse(itinerary, creatorExternalId, false);
        }

        @Test
        void privateItineraryIsNotFoundForOtherUser() {
            TestSecurity.authenticateAs(TestSecurity.user(8L, UUID.randomUUID()));
            Itinerary itinerary = itinerary();
            itinerary.setVisibility(Visibility.PRIVATE);
            when(itineraryRepository.findByExternalIdWithDetails(itineraryExternalId)).thenReturn(Optional.of(itinerary));

            assertThatThrownBy(() -> service.getItineraryDetails(itineraryExternalId))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .extracting("resourceName").isEqualTo("ITINERARY");
        }

        @Test
        void privateItineraryIsNotFoundForAnonymousViewer() {
            Itinerary itinerary = itinerary();
            itinerary.setVisibility(Visibility.PRIVATE);
            when(itineraryRepository.findByExternalIdWithDetails(itineraryExternalId)).thenReturn(Optional.of(itinerary));

            assertThatThrownBy(() -> service.getItineraryDetails(itineraryExternalId))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .extracting("resourceName").isEqualTo("ITINERARY");
        }
    }

    @Test
    void cloneCopiesDaysAndWaypointsAndCountsTheClone() {
        User cloner = signInAs(8L);
        Itinerary source = itinerary();
        ItineraryDay day = day(source);
        day.getWaypoints().add(waypoint(day));
        source.getDays().add(day);
        when(itineraryRepository.findByExternalIdWithDetails(itineraryExternalId)).thenReturn(Optional.of(source));
        when(itineraryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        ItineraryDetailsResponse mapped = new ItineraryDetailsResponse(
                null, "Goa trip (Clone)", null, Visibility.PUBLIC, 0L, cloner.getExternalId(), null, true, List.of());
        when(itineraryMapper.toItineraryDetailsResponse(any(), eq(cloner.getExternalId()), eq(true))).thenReturn(mapped);

        ItineraryDetailsResponse response = service.cloneItinerary(itineraryExternalId);

        assertThat(response).isSameAs(mapped);
        assertThat(source.getTotalClonesCount()).isEqualTo(1L);
        ArgumentCaptor<Itinerary> saved = ArgumentCaptor.forClass(Itinerary.class);
        verify(itineraryRepository, atLeastOnce()).save(saved.capture());
        Itinerary clone = saved.getAllValues().stream()
                .filter(i -> i != source).reduce((first, second) -> second).orElseThrow();
        assertThat(clone.getCreatorId()).isEqualTo(8L);
        assertThat(clone.getTitle()).isEqualTo("Goa trip (Clone)");
        assertThat(clone.getSourceItineraryId()).isEqualTo(100L);
        assertThat(clone.getDays()).hasSize(1);
        ItineraryDay clonedDay = clone.getDays().iterator().next();
        assertThat(clonedDay).isNotSameAs(day);
        assertThat(clonedDay.getItinerary()).isSameAs(clone);
        assertThat(clonedDay.getWaypoints()).singleElement()
                .satisfies(w -> {
                    assertThat(w.getLocationName()).isEqualTo("Baga");
                    assertThat(w.getItineraryDay()).isSameAs(clonedDay);
                });
    }

    @Test
    void cloneOfUnknownItineraryIsNotFound() {
        when(itineraryRepository.findByExternalIdWithDetails(itineraryExternalId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.cloneItinerary(itineraryExternalId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void cloneOfOtherUsersPrivateItineraryIsNotFound() {
        TestSecurity.authenticateAs(TestSecurity.user(8L, UUID.randomUUID()));
        Itinerary source = itinerary();
        source.setVisibility(Visibility.PRIVATE);
        when(itineraryRepository.findByExternalIdWithDetails(itineraryExternalId)).thenReturn(Optional.of(source));

        assertThatThrownBy(() -> service.cloneItinerary(itineraryExternalId))
                .isInstanceOf(ResourceNotFoundException.class)
                .extracting("resourceName").isEqualTo("ITINERARY");
        verify(itineraryRepository, never()).save(any());
        assertThat(source.getTotalClonesCount()).isZero();
    }

    @Test
    void creatorCanCloneOwnPrivateItinerary() {
        User creator = signInAsCreator();
        Itinerary source = itinerary();
        source.setVisibility(Visibility.PRIVATE);
        when(itineraryRepository.findByExternalIdWithDetails(itineraryExternalId)).thenReturn(Optional.of(source));
        when(itineraryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.cloneItinerary(itineraryExternalId);

        ArgumentCaptor<Itinerary> saved = ArgumentCaptor.forClass(Itinerary.class);
        verify(itineraryRepository, atLeastOnce()).save(saved.capture());
        Itinerary clone = saved.getAllValues().stream()
                .filter(i -> i != source).reduce((first, second) -> second).orElseThrow();
        assertThat(clone.getCreatorId()).isEqualTo(creator.getId());
        assertThat(clone.getVisibility()).isEqualTo(Visibility.PRIVATE);
        verify(itineraryMapper).toItineraryDetailsResponse(clone, creator.getExternalId(), true);
    }

    @Nested
    class Listing {

        private Itinerary publicTrip;
        private Itinerary privateTrip;

        @org.junit.jupiter.api.BeforeEach
        void setUp() {
            publicTrip = itinerary();
            privateTrip = itinerary();
            privateTrip.setId(101L);
            privateTrip.setVisibility(Visibility.PRIVATE);
            when(itineraryRepository.findAll()).thenReturn(List.of(publicTrip, privateTrip));
            when(userRepository.findById(CREATOR_ID))
                    .thenReturn(Optional.of(TestSecurity.user(CREATOR_ID, creatorExternalId)));
        }

        @Test
        void anonymousUserSeesOnlyPublicItineraries() {
            service.getAllItineraries();

            verify(itineraryMapper).toItineraryResponse(publicTrip, creatorExternalId);
            verify(itineraryMapper, never()).toItineraryResponse(eq(privateTrip), any());
        }

        @Test
        void creatorAlsoSeesTheirPrivateItineraries() {
            signInAsCreator();

            List<ItineraryResponse> responses = service.getAllItineraries();

            assertThat(responses).hasSize(2);
            verify(itineraryMapper).toItineraryResponse(privateTrip, creatorExternalId);
        }

        @Test
        void otherUserDoesNotSeeSomeoneElsesPrivateItinerary() {
            signInAs(8L);

            assertThat(service.getAllItineraries()).hasSize(1);
        }
    }

    @Nested
    class ByState {

        @Test
        void itinerariesForState() {
            Itinerary itinerary = itinerary();
            when(stateRepository.findById(3)).thenReturn(Optional.of(goa));
            when(itineraryRepository.findByState(goa)).thenReturn(Optional.of(List.of(itinerary)));
            when(userRepository.findById(CREATOR_ID)).thenReturn(Optional.empty());

            assertThat(service.getItinerariesByState(3)).hasSize(1);
            verify(itineraryMapper).toItineraryResponse(itinerary, null);
        }

        private Itinerary privateTripInGoa() {
            Itinerary privateTrip = itinerary();
            privateTrip.setId(101L);
            privateTrip.setVisibility(Visibility.PRIVATE);
            return privateTrip;
        }

        @Test
        void anonymousUserSeesOnlyPublicItinerariesForState() {
            Itinerary publicTrip = itinerary();
            Itinerary privateTrip = privateTripInGoa();
            when(stateRepository.findById(3)).thenReturn(Optional.of(goa));
            when(itineraryRepository.findByState(goa)).thenReturn(Optional.of(List.of(publicTrip, privateTrip)));
            when(userRepository.findById(CREATOR_ID)).thenReturn(Optional.of(TestSecurity.user(CREATOR_ID, creatorExternalId)));

            assertThat(service.getItinerariesByState(3)).hasSize(1);
            verify(itineraryMapper).toItineraryResponse(publicTrip, creatorExternalId);
            verify(itineraryMapper, never()).toItineraryResponse(eq(privateTrip), any());
        }

        @Test
        void otherUserDoesNotSeeSomeoneElsesPrivateItineraryForState() {
            TestSecurity.authenticateAs(TestSecurity.user(8L, UUID.randomUUID()));
            Itinerary publicTrip = itinerary();
            Itinerary privateTrip = privateTripInGoa();
            when(stateRepository.findById(3)).thenReturn(Optional.of(goa));
            when(itineraryRepository.findByState(goa)).thenReturn(Optional.of(List.of(publicTrip, privateTrip)));
            when(userRepository.findById(CREATOR_ID)).thenReturn(Optional.of(TestSecurity.user(CREATOR_ID, creatorExternalId)));

            assertThat(service.getItinerariesByState(3)).hasSize(1);
            verify(itineraryMapper, never()).toItineraryResponse(eq(privateTrip), any());
        }

        @Test
        void creatorAlsoSeesTheirPrivateItinerariesForState() {
            TestSecurity.authenticateAs(TestSecurity.user(CREATOR_ID, creatorExternalId));
            Itinerary publicTrip = itinerary();
            Itinerary privateTrip = privateTripInGoa();
            when(stateRepository.findById(3)).thenReturn(Optional.of(goa));
            when(itineraryRepository.findByState(goa)).thenReturn(Optional.of(List.of(publicTrip, privateTrip)));
            when(userRepository.findById(CREATOR_ID)).thenReturn(Optional.of(TestSecurity.user(CREATOR_ID, creatorExternalId)));

            assertThat(service.getItinerariesByState(3)).hasSize(2);
            verify(itineraryMapper).toItineraryResponse(privateTrip, creatorExternalId);
        }

        @Test
        void unknownStateIsNotFound() {
            when(stateRepository.findById(99)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getItinerariesByState(99)).isInstanceOf(ResourceNotFoundException.class);
            assertThatThrownBy(() -> service.getWaypointsByState(99)).isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        void noItinerariesForStateIsNotFound() {
            when(stateRepository.findById(3)).thenReturn(Optional.of(goa));
            when(itineraryRepository.findByState(goa)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getItinerariesByState(3)).isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        void waypointsForState() {
            Waypoint waypoint = waypoint(day(itinerary()));
            WaypointResponse mapped = new WaypointResponse(waypointExternalId, "Baga", null, 1, null, null);
            when(stateRepository.findById(3)).thenReturn(Optional.of(goa));
            when(waypointRepository.findVisibleByState(goa, null)).thenReturn(Optional.of(List.of(waypoint)));
            when(itineraryMapper.toWaypointResponse(waypoint)).thenReturn(mapped);

            assertThat(service.getWaypointsByState(3)).containsExactly(mapped);
        }

        @Test
        void waypointsForStateAreScopedToSignedInViewer() {
            TestSecurity.authenticateAs(TestSecurity.user(8L, UUID.randomUUID()));
            when(stateRepository.findById(3)).thenReturn(Optional.of(goa));
            when(waypointRepository.findVisibleByState(goa, 8L)).thenReturn(Optional.of(List.of()));

            assertThat(service.getWaypointsByState(3)).isEmpty();
            verify(waypointRepository).findVisibleByState(goa, 8L);
        }

        @Test
        void noWaypointsForStateIsNotFound() {
            when(stateRepository.findById(3)).thenReturn(Optional.of(goa));
            when(waypointRepository.findVisibleByState(goa, null)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getWaypointsByState(3)).isInstanceOf(ResourceNotFoundException.class);
        }
    }
}
