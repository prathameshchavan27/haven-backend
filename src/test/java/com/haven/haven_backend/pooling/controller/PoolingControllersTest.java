package com.haven.haven_backend.pooling.controller;

import com.haven.haven_backend.common.enums.ApprovalStatus;
import com.haven.haven_backend.common.enums.Gender;
import com.haven.haven_backend.common.enums.PoolStatus;
import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.common.exceptions.ForbiddenOperationException;
import com.haven.haven_backend.common.exceptions.GlobalExceptionHandler;
import com.haven.haven_backend.common.exceptions.InvalidStateTransitionException;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.pooling.dto.request.HostelPatchRequest;
import com.haven.haven_backend.pooling.dto.request.HostelRequest;
import com.haven.haven_backend.pooling.dto.response.HostelResponse;
import com.haven.haven_backend.pooling.dto.response.JoinPoolResponse;
import com.haven.haven_backend.pooling.dto.response.PoolMemberResponse;
import com.haven.haven_backend.pooling.dto.response.PoolResponse;
import com.haven.haven_backend.pooling.service.HostelService;
import com.haven.haven_backend.pooling.service.PoolMemberService;
import com.haven.haven_backend.pooling.service.PoolService;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PoolingControllersTest {

    private static MockMvc mvcFor(Object controller) {
        return MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    private static final UUID POOL_ID = UUID.randomUUID();

    private static PoolResponse poolResponse() {
        return new PoolResponse(POOL_ID, PoolType.TRANSPORT, UUID.randomUUID(), null,
                4, 1, 3, PoolStatus.OPEN, null, null, null);
    }

    @Nested
    class Pools {

        private final PoolService poolService = mock(PoolService.class);
        private final MockMvc mvc = mvcFor(new PoolController(poolService));

        @Test
        void createReturns201() throws Exception {
            when(poolService.createPool(any())).thenReturn(poolResponse());

            mvc.perform(post("/v1/pools")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"type\":\"TRANSPORT\",\"hostelHubId\":\"" + UUID.randomUUID() + "\",\"capacity\":4,\"creatorJoining\":true}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.externalId").value(POOL_ID.toString()))
                    .andExpect(jsonPath("$.availableSeats").value(3));
        }

        @Test
        void numericWaypointIdIsRejected() throws Exception {
            mvc.perform(post("/v1/pools")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"type\":\"TRANSPORT\",\"capacity\":4,\"targetWaypointId\":3}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void waypointUuidIsAccepted() throws Exception {
            when(poolService.createPool(any())).thenReturn(poolResponse());
            UUID waypointId = UUID.randomUUID();

            mvc.perform(post("/v1/pools")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"type\":\"TRANSPORT\",\"capacity\":4,\"targetWaypointId\":\"" + waypointId + "\"}"))
                    .andExpect(status().isCreated());
            verify(poolService).createPool(argThat(r -> waypointId.equals(r.targetWaypointId())));
        }

        @Test
        void numericHostelHubIdIsRejected() throws Exception {
            mvc.perform(post("/v1/pools")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"type\":\"TRANSPORT\",\"hostelHubId\":1,\"capacity\":4}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void zeroCapacityIs400WithFieldError() throws Exception {
            mvc.perform(post("/v1/pools")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"type\":\"TRANSPORT\",\"capacity\":0}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("capacity"));
            verifyNoInteractions(poolService);
        }

        @Test
        void pastDepartureTimeIs400() throws Exception {
            mvc.perform(post("/v1/pools")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"type\":\"TRANSPORT\",\"capacity\":4,\"departureTime\":\"2020-01-01T10:00:00\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("departureTime"));
            verifyNoInteractions(poolService);
        }

        @Test
        void futureDepartureTimeIsAccepted() throws Exception {
            when(poolService.createPool(any())).thenReturn(poolResponse());

            mvc.perform(post("/v1/pools")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"type\":\"TRANSPORT\",\"capacity\":4,\"departureTime\":\""
                                    + LocalDateTime.now().plusDays(1).withNano(0) + "\"}"))
                    .andExpect(status().isCreated());
        }

        @Test
        void activityBookingUrlMustBeHttpLink() throws Exception {
            mvc.perform(post("/v1/pools")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"type\":\"ACTIVITY\",\"capacity\":4,\"bookingUrl\":\"javascript:alert(1)\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("bookingUrl"));
            verifyNoInteractions(poolService);
        }

        @Test
        void negativeActivityPriceIs400() throws Exception {
            mvc.perform(post("/v1/pools")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"type\":\"ACTIVITY\",\"capacity\":4,\"pricePerPerson\":-1}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("pricePerPerson"));
            verifyNoInteractions(poolService);
        }

        @Test
        void activityPoolIsAccepted() throws Exception {
            when(poolService.createPool(any())).thenReturn(poolResponse());

            mvc.perform(post("/v1/pools")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"type\":\"ACTIVITY\",\"capacity\":6,\"activityName\":\"Rafting\","
                                    + "\"activityTime\":\"" + LocalDateTime.now().plusDays(1).withNano(0) + "\","
                                    + "\"durationMinutes\":180,\"pricePerPerson\":1500,"
                                    + "\"bookingUrl\":\"https://example.com/rafting\"}"))
                    .andExpect(status().isCreated());
            verify(poolService).createPool(argThat(r -> "Rafting".equals(r.activityName())
                    && r.durationMinutes() == 180));
        }

        @Test
        void patchUpdatesPool() throws Exception {
            when(poolService.updatePool(any(), any())).thenReturn(poolResponse());

            mvc.perform(patch("/v1/pools/{id}", POOL_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"capacity\":5,\"pickupLocation\":\"Gate\",\"bookingUrl\":\"\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.externalId").value(POOL_ID.toString()));
            verify(poolService).updatePool(eq(POOL_ID), argThat(r -> r.capacity() == 5
                    && "Gate".equals(r.pickupLocation()) && "".equals(r.bookingUrl())));
        }

        @Test
        void patchWithPastDepartureIs400() throws Exception {
            mvc.perform(patch("/v1/pools/{id}", POOL_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"departureTime\":\"2020-01-01T10:00:00\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("departureTime"));
            verifyNoInteractions(poolService);
        }

        @Test
        void patchCapacityBelowFilledIs409() throws Exception {
            when(poolService.updatePool(any(), any()))
                    .thenThrow(new IllegalStateException("Capacity can't be below the 2 seats already taken."));

            mvc.perform(patch("/v1/pools/{id}", POOL_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"capacity\":1}"))
                    .andExpect(status().isConflict());
        }

        @Test
        void getReturnsPool() throws Exception {
            when(poolService.getPool(POOL_ID)).thenReturn(poolResponse());

            mvc.perform(get("/v1/pools/{id}", POOL_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("OPEN"));
        }

        @Test
        void getUnknownPoolIs404() throws Exception {
            when(poolService.getPool(POOL_ID)).thenThrow(new ResourceNotFoundException("POOL", POOL_ID));

            mvc.perform(get("/v1/pools/{id}", POOL_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.errorCode").value("POOL_NOT_FOUND"));
        }

        @Test
        void invalidPoolIdIs400() throws Exception {
            mvc.perform(get("/v1/pools/{id}", "not-a-uuid"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void malformedJsonIs400() throws Exception {
            mvc.perform(post("/v1/pools")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{not json"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void unsupportedMethodIs405() throws Exception {
            mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/v1/pools/{id}", POOL_ID))
                    .andExpect(status().isMethodNotAllowed());
        }

        @Test
        void joinPassesRequestedSeats() throws Exception {
            when(poolService.joinPool(POOL_ID, 2))
                    .thenReturn(new JoinPoolResponse(UUID.randomUUID(), POOL_ID, 2, ApprovalStatus.PENDING));

            mvc.perform(post("/v1/pools/{id}/join", POOL_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"requestedSeats\":2}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.approvalStatus").value("PENDING"));
        }

        @Test
        void joinWithZeroSeatsIs400() throws Exception {
            mvc.perform(post("/v1/pools/{id}/join", POOL_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"requestedSeats\":0}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("requestedSeats"));
            verifyNoInteractions(poolService);
        }

        @Test
        void joinFullPoolIs409() throws Exception {
            when(poolService.joinPool(POOL_ID, 5)).thenThrow(new IllegalStateException("Not enough seats available in the pool"));

            mvc.perform(post("/v1/pools/{id}/join", POOL_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"requestedSeats\":5}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.errorCode").value("INVALID_OPERATION"));
        }

        @Test
        void lockDepartAndCancelRouteToService() throws Exception {
            when(poolService.lock(POOL_ID)).thenReturn("Pool locked successfully.");
            when(poolService.depart(POOL_ID)).thenReturn("Departure confirmed successfully.");
            when(poolService.cancel(POOL_ID)).thenReturn("Cancellation confirmed successfully.");

            mvc.perform(post("/v1/pools/{id}/lock", POOL_ID))
                    .andExpect(status().isOk())
                    .andExpect(content().string("Pool locked successfully."));
            mvc.perform(post("/v1/pools/{id}/depart", POOL_ID))
                    .andExpect(status().isOk())
                    .andExpect(content().string("Departure confirmed successfully."));
            mvc.perform(post("/v1/pools/{id}/cancel", POOL_ID))
                    .andExpect(status().isOk())
                    .andExpect(content().string("Cancellation confirmed successfully."));
        }

        @Test
        void departingOpenPoolIs409() throws Exception {
            when(poolService.depart(POOL_ID)).thenThrow(new InvalidStateTransitionException("OPEN", "OWNER_CONFIRMED_DEPARTURE"));

            mvc.perform(post("/v1/pools/{id}/depart", POOL_ID))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.errorCode").value("INVALID_STATE_TRANSITION"));
        }

        @Test
        void lockByNonOwnerIs403() throws Exception {
            when(poolService.lock(POOL_ID))
                    .thenThrow(new ForbiddenOperationException("Only the pool owner can change the pool's status."));

            mvc.perform(post("/v1/pools/{id}/lock", POOL_ID))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
        }

        @Test
        void membersUsesPoolIdFromPath() throws Exception {
            UUID memberId = UUID.randomUUID();
            when(poolService.getPoolMembers(POOL_ID)).thenReturn(List.of(
                    new PoolMemberResponse(memberId, POOL_ID, UUID.randomUUID(), "meera", Gender.FEMALE, ApprovalStatus.PENDING, 1)));

            mvc.perform(get("/v1/pools/{id}/members", POOL_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].externalId").value(memberId.toString()))
                    .andExpect(jsonPath("$[0].username").value("meera"))
                    .andExpect(jsonPath("$[0].gender").value("FEMALE"))
                    .andExpect(jsonPath("$[0].approvalStatus").value("PENDING"));
        }

        @Test
        void myMembershipReturnsMemberIdNeededForCancel() throws Exception {
            UUID memberId = UUID.randomUUID();
            when(poolService.getMyMembership(POOL_ID)).thenReturn(
                    new PoolMemberResponse(memberId, POOL_ID, UUID.randomUUID(), "meera", Gender.FEMALE, ApprovalStatus.CONFIRMED, 2));

            mvc.perform(get("/v1/pools/{id}/members/me", POOL_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.externalId").value(memberId.toString()))
                    .andExpect(jsonPath("$.approvalStatus").value("CONFIRMED"));
        }

        @Test
        void myMembershipWhenNotJoinedIs404() throws Exception {
            when(poolService.getMyMembership(POOL_ID)).thenThrow(new ResourceNotFoundException("POOL_MEMBER", POOL_ID));

            mvc.perform(get("/v1/pools/{id}/members/me", POOL_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.errorCode").value("POOL_MEMBER_NOT_FOUND"));
        }

        @Test
        void listPassesFiltersAndPaging() throws Exception {
            Pageable pageable = PageRequest.of(1, 5);
            when(poolService.getPools(pageable, PoolType.TRANSPORT, PoolStatus.OPEN))
                    .thenReturn(new PageImpl<>(List.of(poolResponse()), pageable, 6));

            mvc.perform(get("/v1/pools").param("type", "TRANSPORT").param("status", "OPEN")
                            .param("page", "1").param("size", "5"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[0].externalId").value(POOL_ID.toString()));
        }
    }

    @Nested
    class PoolMembers {

        private final PoolMemberService service = mock(PoolMemberService.class);
        private final MockMvc mvc = mvcFor(new PoolMemberController(service));
        private final UUID memberId = UUID.randomUUID();

        @Test
        void approve() throws Exception {
            when(service.approvePoolMember(memberId)).thenReturn("Pool member approved successfully");

            mvc.perform(patch("/v1/pool-members/{id}/approve", memberId))
                    .andExpect(status().isOk())
                    .andExpect(content().string("Pool member approved successfully"));
        }

        @Test
        void approveByNonOwnerIs403() throws Exception {
            when(service.approvePoolMember(memberId))
                    .thenThrow(new ForbiddenOperationException("Only the pool owner can approve pool members."));

            mvc.perform(patch("/v1/pool-members/{id}/approve", memberId))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
        }

        @Test
        void reject() throws Exception {
            when(service.rejectPoolMember(memberId)).thenReturn("Pool member rejected successfully");

            mvc.perform(patch("/v1/pool-members/{id}/reject", memberId))
                    .andExpect(status().isOk())
                    .andExpect(content().string("Pool member rejected successfully"));
        }

        @Test
        void rejectingProcessedMemberIs409() throws Exception {
            when(service.rejectPoolMember(memberId)).thenThrow(new IllegalStateException("Pool member is already processed."));

            mvc.perform(patch("/v1/pool-members/{id}/reject", memberId))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.errorCode").value("INVALID_OPERATION"));
        }

        @Test
        void cancel() throws Exception {
            when(service.cancelPoolMember(memberId)).thenReturn("Pool member cancelled successfully");

            mvc.perform(patch("/v1/pool-members/{id}/cancel", memberId))
                    .andExpect(status().isOk());
        }

        @Test
        void cancelWithInvalidTransitionIs409() throws Exception {
            when(service.cancelPoolMember(memberId))
                    .thenThrow(new InvalidStateTransitionException("OPEN", "MEMBER_CANCELED"));

            mvc.perform(patch("/v1/pool-members/{id}/cancel", memberId))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.errorCode").value("INVALID_STATE_TRANSITION"));
        }
    }

    @Nested
    class Hostels {

        private final HostelService service = mock(HostelService.class);
        private final MockMvc mvc = mvcFor(new HostelHubController(service));
        private final UUID hostelId = UUID.randomUUID();
        private final HostelResponse hostel =
                new HostelResponse(hostelId, "Zostel", "Goa", "zostel-goa-ab12", "ACTIVE");

        @Test
        void createReturns201() throws Exception {
            when(service.createHostel(new HostelRequest("Zostel", "Goa"))).thenReturn(hostel);

            mvc.perform(post("/v1/hostels")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"hostelName\":\"Zostel\",\"cityLocation\":\"Goa\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.qrSlugKey").value("zostel-goa-ab12"));
        }

        @Test
        void getById() throws Exception {
            when(service.getHostelByExternalId(hostelId)).thenReturn(hostel);

            mvc.perform(get("/v1/hostels/{id}", hostelId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hostelName").value("Zostel"));
        }

        @Test
        void listMine() throws Exception {
            when(service.getAllHostels()).thenReturn(List.of(hostel));

            mvc.perform(get("/v1/hostels"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].externalId").value(hostelId.toString()));
        }

        @Test
        void patchUpdatesHostel() throws Exception {
            when(service.updateHostel(eq(hostelId), eq(new HostelPatchRequest("New", null)))).thenReturn(hostel);

            mvc.perform(patch("/v1/hostels/{id}", hostelId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"hostelName\":\"New\"}"))
                    .andExpect(status().isOk());
            verify(service).updateHostel(hostelId, new HostelPatchRequest("New", null));
        }

        @Test
        void patchByNonOwnerIs403() throws Exception {
            when(service.updateHostel(eq(hostelId), any()))
                    .thenThrow(new ForbiddenOperationException("Only the hostel owner can update the hostel."));

            mvc.perform(patch("/v1/hostels/{id}", hostelId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"hostelName\":\"New\"}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
        }

        @Test
        void boardBySlug() throws Exception {
            when(service.getHostelByQrSlugKey("zostel-goa-ab12")).thenReturn(hostel);

            mvc.perform(get("/v1/hostels/boards/{slug}", "zostel-goa-ab12"))
                    .andExpect(status().isOk());
        }

        @Test
        void unknownBoardIs404() throws Exception {
            when(service.getHostelByQrSlugKey("nope")).thenThrow(new ResourceNotFoundException("HOSTEL", "nope"));

            mvc.perform(get("/v1/hostels/boards/{slug}", "nope"))
                    .andExpect(status().isNotFound());
        }

        @Test
        void poolsForHostel() throws Exception {
            when(service.getPoolsForHostel(hostelId)).thenReturn(List.of(poolResponse()));

            mvc.perform(get("/v1/hostels/{id}/pools", hostelId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].capacity").value(4));
        }
    }
}
