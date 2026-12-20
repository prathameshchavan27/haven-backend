package com.haven.haven_backend.web;

import com.haven.haven_backend.itinerary.controller.ItineraryController;

import com.haven.haven_backend.common.enums.Gender;
import com.haven.haven_backend.common.enums.TravelTags;
import com.haven.haven_backend.common.enums.Visibility;
import com.haven.haven_backend.common.exceptions.GlobalExceptionHandler;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.identity.controller.UserController;
import com.haven.haven_backend.identity.dto.request.CompleteProfileRequest;
import com.haven.haven_backend.identity.dto.response.UserProfileResponse;
import com.haven.haven_backend.identity.service.UserService;
import com.haven.haven_backend.itinerary.dto.request.ItineraryRequest;
import com.haven.haven_backend.itinerary.dto.response.ItineraryDetailsResponse;
import com.haven.haven_backend.itinerary.dto.response.ItineraryResponse;
import com.haven.haven_backend.itinerary.dto.response.WaypointResponse;
import com.haven.haven_backend.itinerary.service.ItineraryService;
import com.haven.haven_backend.masterdata.controller.MasterDataController;
import com.haven.haven_backend.masterdata.entity.Country;
import com.haven.haven_backend.masterdata.entity.State;
import com.haven.haven_backend.masterdata.repository.CountryRepository;
import com.haven.haven_backend.masterdata.repository.StateRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ItineraryUserMasterDataControllersTest {

    private static MockMvc mvcFor(Object controller) {
        return MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Nested
    class Itineraries {

        private final ItineraryService service = mock(ItineraryService.class);
        private final MockMvc mvc = mvcFor(new ItineraryController(service));
        private final UUID id = UUID.randomUUID();
        private final ItineraryResponse summary =
                new ItineraryResponse(id, "Goa", "Beaches", Visibility.PUBLIC, UUID.randomUUID());

        @Test
        void createReturns201() throws Exception {
            when(service.create(new ItineraryRequest("Goa", "Beaches", Visibility.PUBLIC, 3))).thenReturn(summary);

            mvc.perform(post("/v1/itineraries")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Goa\",\"description\":\"Beaches\",\"visibility\":\"PUBLIC\",\"stateId\":3}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.itineraryExternalId").value(id.toString()));
        }

        @Test
        void listAll() throws Exception {
            when(service.getAllItineraries()).thenReturn(List.of(summary));

            mvc.perform(get("/v1/itineraries"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].title").value("Goa"));
        }

        @Test
        void listByState() throws Exception {
            when(service.getItinerariesByState(3)).thenReturn(List.of(summary));

            mvc.perform(get("/v1/itineraries/state/3")).andExpect(status().isOk());
        }

        @Test
        void update() throws Exception {
            when(service.update(eq(id), any())).thenReturn(summary);

            mvc.perform(patch("/v1/itineraries/{id}", id)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\":\"Goa\"}"))
                    .andExpect(status().isOk());
        }

        @Test
        void details() throws Exception {
            when(service.getItineraryDetails(id)).thenReturn(new ItineraryDetailsResponse(
                    id, "Goa", null, Visibility.PUBLIC, 0L, null, null, false, List.of()));

            mvc.perform(get("/v1/itineraries/{id}", id))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.cloned").value(false));
        }

        @Test
        void unknownItineraryIs404() throws Exception {
            when(service.getItineraryDetails(id)).thenThrow(new ResourceNotFoundException("ITINERARY", id));

            mvc.perform(get("/v1/itineraries/{id}", id))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.errorCode").value("ITINERARY_NOT_FOUND"));
        }

        @Test
        void addAndDeleteDay() throws Exception {
            when(service.addItineraryDay(id)).thenReturn("Day added to Itinerary");
            when(service.deleteItineraryDay(id)).thenReturn("Itinerary day deleted");

            mvc.perform(post("/v1/itineraries/{id}/days", id))
                    .andExpect(status().isCreated())
                    .andExpect(content().string("Day added to Itinerary"));
            mvc.perform(delete("/v1/itineraries/days/{id}", id))
                    .andExpect(status().isOk());
        }

        @Test
        void waypointEndpoints() throws Exception {
            when(service.addWaypoint(eq(id), any())).thenReturn("Waypoint added to day");
            when(service.updateWaypoint(eq(id), any())).thenReturn("Waypoint updated");
            when(service.deleteWaypoint(id)).thenReturn("Waypoint deleted");
            when(service.getWaypointsByState(3)).thenReturn(List.of(
                    new WaypointResponse(id, "Baga", null, 1, null, null)));
            String body = "{\"locationName\":\"Baga\",\"city\":\"Calangute\",\"sequencePosition\":1}";

            mvc.perform(post("/v1/itineraries/days/{id}/waypoints", id)
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isCreated());
            mvc.perform(patch("/v1/itineraries/days/waypoints/{id}", id)
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isOk());
            mvc.perform(delete("/v1/itineraries/days/waypoints/{id}", id))
                    .andExpect(status().isOk());
            mvc.perform(get("/v1/itineraries/waypoints/state/3"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].locationName").value("Baga"));
        }

        @Test
        void cloneReturns201() throws Exception {
            when(service.cloneItinerary(id)).thenReturn(new ItineraryDetailsResponse(
                    UUID.randomUUID(), "Goa (Clone)", null, Visibility.PUBLIC, 0L, null, null, true, List.of()));

            mvc.perform(post("/v1/itineraries/{id}/clone", id))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.cloned").value(true));
        }
    }

    @Nested
    class Users {

        private final UserService service = mock(UserService.class);
        private final MockMvc mvc = mvcFor(new UserController(service));
        private final UserProfileResponse profile = new UserProfileResponse(
                UUID.randomUUID(), "alice", Gender.FEMALE, "Panaji", "Goa", "India", "IND", true, List.of(TravelTags.FOODIE));

        @Test
        void completeProfile() throws Exception {
            when(service.completeProfile(new CompleteProfileRequest("Panaji", 3, List.of(TravelTags.FOODIE), Gender.FEMALE)))
                    .thenReturn(profile);

            mvc.perform(put("/v1/users/complete-profile")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"hometown\":\"Panaji\",\"stateId\":3,\"travelTags\":[\"FOODIE\"],\"gender\":\"FEMALE\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.countryIso").value("IND"))
                    .andExpect(jsonPath("$.travelTags[0]").value("FOODIE"));
        }

        @Test
        void getProfile() throws Exception {
            when(service.getUserProfile()).thenReturn(profile);

            mvc.perform(get("/v1/users/profile"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.username").value("alice"))
                    .andExpect(jsonPath("$.gender").value("FEMALE"));
        }
    }

    @Nested
    class MasterData {

        private final CountryRepository countryRepository = mock(CountryRepository.class);
        private final StateRepository stateRepository = mock(StateRepository.class);
        private final MockMvc mvc = mvcFor(new MasterDataController(countryRepository, stateRepository));

        @Test
        void listsCountries() throws Exception {
            when(countryRepository.findAll()).thenReturn(List.of(
                    Country.builder().id(1).name("India").isoCode("IND").build()));

            mvc.perform(get("/v1/masterdata/countries"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].code").value("IND"));
        }

        @Test
        void listsStatesOfCountry() throws Exception {
            when(stateRepository.findByCountryId(1)).thenReturn(List.of(
                    State.builder().id(3).name("Goa").stateCode("GA").build()));

            mvc.perform(get("/v1/masterdata/countries/1/states"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].name").value("Goa"))
                    .andExpect(jsonPath("$[0].countryId").value(1));
        }
    }
}
