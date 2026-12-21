package com.haven.haven_backend.mapper;

import com.haven.haven_backend.common.enums.Gender;
import com.haven.haven_backend.common.enums.HostelStatus;
import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.common.enums.TravelTags;
import com.haven.haven_backend.common.enums.VehicleCategory;
import com.haven.haven_backend.common.enums.Visibility;
import com.haven.haven_backend.identity.dto.response.UserProfileResponse;
import com.haven.haven_backend.identity.entity.User;
import com.haven.haven_backend.identity.mapper.IdentityMapperImpl;
import com.haven.haven_backend.itinerary.dto.response.ItineraryDetailsResponse;
import com.haven.haven_backend.itinerary.dto.response.ItineraryResponse;
import com.haven.haven_backend.itinerary.entity.Itinerary;
import com.haven.haven_backend.itinerary.entity.ItineraryDay;
import com.haven.haven_backend.itinerary.entity.Waypoint;
import com.haven.haven_backend.itinerary.mapper.ItineraryMapperImpl;
import com.haven.haven_backend.masterdata.entity.Country;
import com.haven.haven_backend.masterdata.entity.State;
import com.haven.haven_backend.pooling.dto.request.CreatePoolRequest;
import com.haven.haven_backend.pooling.dto.response.ActivityPoolDetailsResponse;
import com.haven.haven_backend.pooling.dto.response.HostelResponse;
import com.haven.haven_backend.pooling.dto.response.TransportPoolDetailsResponse;
import com.haven.haven_backend.pooling.entity.ActivityPoolDetails;
import com.haven.haven_backend.pooling.entity.HostelHub;
import com.haven.haven_backend.pooling.entity.Pool;
import com.haven.haven_backend.pooling.entity.TransportPoolDetails;
import com.haven.haven_backend.pooling.mapper.HostelMapperImpl;
import com.haven.haven_backend.pooling.mapper.PoolMapperImpl;
import com.haven.haven_backend.support.TestSecurity;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MapperTest {

    @Nested
    class Hostel {

        private final HostelMapperImpl mapper = new HostelMapperImpl();

        @Test
        void mapsHostelWithStatusAsString() {
            UUID id = UUID.randomUUID();
            HostelHub hostel = HostelHub.builder()
                    .externalId(id).hostelName("Zostel").cityLocation("Goa")
                    .qrSlugKey("zostel-goa-ab12").status(HostelStatus.ACTIVE).build();

            assertThat(mapper.toHostelResponse(hostel))
                    .isEqualTo(new HostelResponse(id, "Zostel", "Goa", "zostel-goa-ab12", "ACTIVE"));
        }

        @Test
        void mapsListAndNulls() {
            assertThat(mapper.toHostelResponse(null)).isNull();
            assertThat(mapper.toHostelResponseList(null)).isNull();
            assertThat(mapper.toHostelResponseList(List.of(HostelHub.builder().build()))).hasSize(1);
        }
    }

    @Nested
    class PoolMapping {

        private final PoolMapperImpl mapper = new PoolMapperImpl();

        private final LocalDateTime departure = LocalDateTime.of(2026, 12, 20, 9, 0);
        private final CreatePoolRequest request = new CreatePoolRequest(
                PoolType.TRANSPORT, UUID.randomUUID(), 4, true, UUID.randomUUID(), "Gate", "Anjuna", VehicleCategory.SCOOTER,
                departure, null, null, null, null, null, null, null, null);

        @Test
        void mapsTransportDetailsWithWaypointUuidAndName() {
            UUID waypointId = UUID.randomUUID();
            TransportPoolDetails details = TransportPoolDetails.builder()
                    .customPickupLocation("Gate").targetWaypointId(9L).targetDestinationName("Baga")
                    .vehicleCategory(VehicleCategory.CAB).departureTime(departure).build();
            Waypoint waypoint = Waypoint.builder().id(9L).externalId(waypointId).locationName("Baga Beach").build();

            assertThat(mapper.toTransportDetailsResponse(details, waypoint)).isEqualTo(
                    new TransportPoolDetailsResponse(
                            "Gate", waypointId, "Baga Beach", "Baga", VehicleCategory.CAB, departure));
        }

        @Test
        void missingWaypointLeavesDestinationEmpty() {
            TransportPoolDetails details = TransportPoolDetails.builder()
                    .customPickupLocation("Gate").targetDestinationName("Badrinath")
                    .vehicleCategory(VehicleCategory.CAB).build();

            TransportPoolDetailsResponse response = mapper.toTransportDetailsResponse(details, null);

            assertThat(response.customPickupLocation()).isEqualTo("Gate");
            assertThat(response.targetWaypointId()).isNull();
            assertThat(response.targetWaypointName()).isNull();
            assertThat(response.targetDestinationName()).isEqualTo("Badrinath");
            assertThat(mapper.toTransportDetailsResponse(null, null)).isNull();
        }

        @Test
        void mapsActivityDetailsWithWaypoint() {
            UUID waypointId = UUID.randomUUID();
            LocalDateTime start = LocalDateTime.of(2026, 12, 22, 7, 0);
            ActivityPoolDetails details = ActivityPoolDetails.builder()
                    .activityName("Rafting").location("Shivpuri").targetWaypointId(10L).meetingPoint("Hostel lobby")
                    .activityTime(start).durationMinutes(180).pricePerPerson(new BigDecimal("1500.00"))
                    .description("Bring a change of clothes").bookingUrl("https://example.com/rafting").build();
            Waypoint waypoint = Waypoint.builder().id(10L).externalId(waypointId).locationName("Shivpuri").build();

            assertThat(mapper.toActivityDetailsResponse(details, waypoint)).isEqualTo(new ActivityPoolDetailsResponse(
                    "Rafting", "Shivpuri", waypointId, "Shivpuri", "Hostel lobby", start, 180, new BigDecimal("1500.00"),
                    "Bring a change of clothes", "https://example.com/rafting"));
        }

        @Test
        void mapsActivityDetailsWithoutWaypoint() {
            ActivityPoolDetails details = ActivityPoolDetails.builder().activityName("Sunset trek").location("Kunjapuri").build();

            ActivityPoolDetailsResponse response = mapper.toActivityDetailsResponse(details, null);

            assertThat(response.activityName()).isEqualTo("Sunset trek");
            assertThat(response.location()).isEqualTo("Kunjapuri");
            assertThat(response.targetWaypointId()).isNull();
            assertThat(response.targetWaypointName()).isNull();
            assertThat(mapper.toActivityDetailsResponse(null, null)).isNull();
        }

        @Test
        void mapsRequestToPool() {
            Pool pool = mapper.toPool(request);

            assertThat(pool.getType()).isEqualTo(PoolType.TRANSPORT);
            assertThat(pool.getCapacity()).isEqualTo(4);
            assertThat(pool.getExternalId()).isNull();
            assertThat(mapper.toPool(null)).isNull();
        }

        @Test
        void mapsRequestToTransportDetails() {
            TransportPoolDetails details = mapper.toTransportDetails(request);

            assertThat(details.getVehicleCategory()).isEqualTo(VehicleCategory.SCOOTER);
            assertThat(details.getDepartureTime()).isEqualTo(departure);
            assertThat(details.getPoolId()).isNull();
            assertThat(details.getTargetWaypointId()).isNull();
            assertThat(details.getTargetDestinationName()).isEqualTo("Anjuna");
            assertThat(mapper.toTransportDetails(null)).isNull();
        }
    }

    @Nested
    class Identity {

        private final IdentityMapperImpl mapper = new IdentityMapperImpl();

        @Test
        void flattensStateAndCountry() {
            UUID id = UUID.randomUUID();
            User user = TestSecurity.user(1L, id);
            user.setHometown("Panaji");
            user.setGender(Gender.FEMALE);
            user.setIsProfileComplete(true);
            user.setState(State.builder().name("Goa")
                    .country(Country.builder().name("India").isoCode("IND").build()).build());
            user.setTravelTags(new ArrayList<>(List.of(TravelTags.FOODIE)));

            UserProfileResponse response = mapper.toUserProfileResponse(user);

            assertThat(response).isEqualTo(new UserProfileResponse(
                    id, "user1", Gender.FEMALE, "Panaji", "Goa", "India", "IND", true, List.of(TravelTags.FOODIE)));
            assertThat(response.travelTags()).isNotSameAs(user.getTravelTags());
        }

        @Test
        void userWithoutStateOrTags() {
            User user = TestSecurity.user(1L, UUID.randomUUID());
            user.setTravelTags(null);

            UserProfileResponse response = mapper.toUserProfileResponse(user);

            assertThat(response.gender()).isNull();
            assertThat(response.stateName()).isNull();
            assertThat(response.countryIso()).isNull();
            assertThat(response.travelTags()).isNull();
            assertThat(mapper.toUserProfileResponse(null)).isNull();
        }
    }

    @Nested
    class ItineraryMapping {

        private final ItineraryMapperImpl mapper = new ItineraryMapperImpl();

        @Test
        void mapsSummaryWithCreator() {
            UUID id = UUID.randomUUID();
            UUID creator = UUID.randomUUID();
            Itinerary itinerary = Itinerary.builder()
                    .externalId(id).title("Goa").description("Beaches").visibility(Visibility.PUBLIC).build();

            assertThat(mapper.toItineraryResponse(itinerary, creator))
                    .isEqualTo(new ItineraryResponse(id, "Goa", "Beaches", Visibility.PUBLIC, creator));
            assertThat(mapper.toItineraryResponse(null, null)).isNull();
        }

        @Test
        void mapsDetailsWithNestedDaysAndWaypoints() {
            UUID creator = UUID.randomUUID();
            Itinerary itinerary = Itinerary.builder().title("Goa").visibility(Visibility.PRIVATE).totalClonesCount(2L).build();
            ItineraryDay day = ItineraryDay.builder().dayNumber(1).build();
            day.getWaypoints().add(Waypoint.builder()
                    .locationName("Baga").sequencePosition(1).activityNotes(Map.of("k", "v")).build());
            itinerary.getDays().add(day);

            ItineraryDetailsResponse response = mapper.toItineraryDetailsResponse(itinerary, creator, true);

            assertThat(response.title()).isEqualTo("Goa");
            assertThat(response.creatorExternalId()).isEqualTo(creator);
            assertThat(response.cloned()).isTrue();
            assertThat(response.totalClonesCount()).isEqualTo(2L);
            assertThat(response.days()).singleElement().satisfies(d -> {
                assertThat(d.dayNumber()).isEqualTo(1);
                assertThat(d.waypoints()).singleElement().satisfies(w -> {
                    assertThat(w.locationName()).isEqualTo("Baga");
                    assertThat(w.activityNotes()).containsEntry("k", "v");
                });
            });
        }

        @Test
        void handlesNulls() {
            assertThat(mapper.toItineraryDetailsResponse(null, null, false)).isNull();
            assertThat(mapper.toItineraryDayResponse(null)).isNull();
            assertThat(mapper.toWaypointResponse(null)).isNull();
        }
    }
}
