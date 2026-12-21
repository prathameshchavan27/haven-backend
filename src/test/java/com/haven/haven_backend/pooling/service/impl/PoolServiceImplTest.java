package com.haven.haven_backend.pooling.service.impl;

import com.haven.haven_backend.common.enums.ApprovalStatus;
import com.haven.haven_backend.common.enums.Gender;
import com.haven.haven_backend.common.enums.PoolStatus;
import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.common.enums.VehicleCategory;
import com.haven.haven_backend.common.exceptions.ForbiddenOperationException;
import com.haven.haven_backend.common.exceptions.InvalidStateTransitionException;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.identity.entity.User;
import com.haven.haven_backend.identity.repository.UserRepository;
import com.haven.haven_backend.pooling.dto.request.CreatePoolRequest;
import com.haven.haven_backend.pooling.dto.request.UpdatePoolRequest;
import com.haven.haven_backend.pooling.dto.response.JoinPoolResponse;
import com.haven.haven_backend.pooling.dto.response.PoolDetailsResponse;
import com.haven.haven_backend.pooling.dto.response.PoolMemberResponse;
import com.haven.haven_backend.pooling.dto.response.PoolResponse;
import com.haven.haven_backend.pooling.dto.response.TransportPoolDetailsResponse;
import com.haven.haven_backend.pooling.entity.HostelHub;
import com.haven.haven_backend.pooling.entity.Pool;
import com.haven.haven_backend.pooling.entity.PoolMember;
import com.haven.haven_backend.pooling.mapper.PoolMapper;
import com.haven.haven_backend.pooling.repository.HostelRepository;
import com.haven.haven_backend.pooling.repository.PoolMemberRepository;
import com.haven.haven_backend.pooling.repository.PoolRepository;
import com.haven.haven_backend.pooling.strategy.PoolStateMachine;
import com.haven.haven_backend.pooling.strategy.PoolStrategy;
import com.haven.haven_backend.pooling.strategy.PoolStrategyFactory;
import com.haven.haven_backend.support.TestSecurity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PoolServiceImplTest {

    @Mock private PoolStrategyFactory poolStrategyFactory;
    @Mock private PoolRepository poolRepository;
    @Mock private HostelRepository hostelRepository;
    @Mock private PoolMemberRepository poolMemberRepository;
    @Mock private UserRepository userRepository;
    @Mock private PoolMapper poolMapper;
    @Mock private PoolStrategy strategy;
    @Spy private PoolStateMachine poolStateMachine = new PoolStateMachine();

    @InjectMocks
    private PoolServiceImpl poolService;

    private final UUID userExternalId = UUID.randomUUID();
    private final UUID poolExternalId = UUID.randomUUID();
    private final UUID hubExternalId = UUID.randomUUID();
    private final UUID waypointExternalId = UUID.randomUUID();
    private final PoolDetailsResponse details =
            new TransportPoolDetailsResponse(
                    "Gate", UUID.randomUUID(), "Baga Beach", "Baga Beach", VehicleCategory.CAB, null);

    private User user;

    @BeforeEach
    void setUp() {
        user = TestSecurity.user(1L, userExternalId);
        TestSecurity.authenticateAs(user);
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    private HostelHub hub() {
        return HostelHub.builder().id(5L).externalId(hubExternalId).build();
    }

    private Pool openPool(int capacity, int filledSeats) {
        return Pool.builder()
                .id(10L)
                .externalId(poolExternalId)
                .type(PoolType.TRANSPORT)
                .ownerId(UUID.randomUUID())
                .hostelHub(hub())
                .capacity(capacity)
                .filledSeats(filledSeats)
                .status(PoolStatus.OPEN)
                .build();
    }

    private CreatePoolRequest createRequest(Boolean creatorJoining) {
        return createRequest(4, creatorJoining);
    }

    private CreatePoolRequest createRequest(int capacity, Boolean creatorJoining) {
        return createRequest(hubExternalId, capacity, creatorJoining);
    }

    private CreatePoolRequest createRequest(UUID hostelHubId, int capacity, Boolean creatorJoining) {
        return new CreatePoolRequest(
                PoolType.TRANSPORT, hostelHubId, capacity, creatorJoining,
                waypointExternalId, "Gate", null, VehicleCategory.CAB, null,
                null, null, null, null, null, null, null, null
        );
    }

    @Nested
    class CreatePool {

        @Test
        void creatorJoiningTakesOneSeatAndIsConfirmed() {
            when(poolStrategyFactory.getStrategy(PoolType.TRANSPORT)).thenReturn(strategy);
            when(hostelRepository.findByExternalId(hubExternalId)).thenReturn(Optional.of(hub()));
            when(strategy.getDetailsResponse(any())).thenReturn(details);

            PoolResponse response = poolService.createPool(createRequest(true));

            ArgumentCaptor<Pool> savedPool = ArgumentCaptor.forClass(Pool.class);
            verify(poolRepository).save(savedPool.capture());
            assertThat(savedPool.getValue().getOwnerId()).isEqualTo(userExternalId);
            assertThat(savedPool.getValue().getStatus()).isEqualTo(PoolStatus.OPEN);
            verify(strategy).createDetails(savedPool.getValue(), createRequest(true));

            ArgumentCaptor<PoolMember> member = ArgumentCaptor.forClass(PoolMember.class);
            verify(poolMemberRepository).save(member.capture());
            assertThat(member.getValue().getPassengerId()).isEqualTo(userExternalId);
            assertThat(member.getValue().getApprovalStatus()).isEqualTo(ApprovalStatus.CONFIRMED);
            assertThat(member.getValue().getRequestedSeats()).isEqualTo(1);

            assertThat(response.filledSeats()).isEqualTo(1);
            assertThat(response.availableSeats()).isEqualTo(3);
            assertThat(response.ownerId()).isEqualTo(userExternalId);
            assertThat(response.hostelHubId()).isEqualTo(hubExternalId);
            assertThat(response.details()).isSameAs(details);
        }

        @Test
        void creatorNotJoiningLeavesAllSeatsFree() {
            when(poolStrategyFactory.getStrategy(PoolType.TRANSPORT)).thenReturn(strategy);
            when(hostelRepository.findByExternalId(hubExternalId)).thenReturn(Optional.of(hub()));

            PoolResponse response = poolService.createPool(createRequest(false));

            verify(poolMemberRepository, never()).save(any());
            assertThat(response.filledSeats()).isZero();
            assertThat(response.availableSeats()).isEqualTo(4);
        }

        @Test
        void nullCreatorJoiningIsTreatedAsNotJoining() {
            when(poolStrategyFactory.getStrategy(PoolType.TRANSPORT)).thenReturn(strategy);
            when(hostelRepository.findByExternalId(hubExternalId)).thenReturn(Optional.of(hub()));

            PoolResponse response = poolService.createPool(createRequest(null));

            verify(poolMemberRepository, never()).save(any());
            assertThat(response.filledSeats()).isZero();
        }

        @Test
        void creatorJoiningSingleSeatPoolLocksIt() {
            when(poolStrategyFactory.getStrategy(PoolType.TRANSPORT)).thenReturn(strategy);
            when(hostelRepository.findByExternalId(hubExternalId)).thenReturn(Optional.of(hub()));

            PoolResponse response = poolService.createPool(createRequest(1, true));

            assertThat(response.status()).isEqualTo(PoolStatus.LOCKED);
            assertThat(response.filledSeats()).isEqualTo(1);
            assertThat(response.availableSeats()).isZero();
        }

        @Test
        void singleSeatPoolWithoutCreatorStaysOpen() {
            when(poolStrategyFactory.getStrategy(PoolType.TRANSPORT)).thenReturn(strategy);
            when(hostelRepository.findByExternalId(hubExternalId)).thenReturn(Optional.of(hub()));

            PoolResponse response = poolService.createPool(createRequest(1, null));

            assertThat(response.status()).isEqualTo(PoolStatus.OPEN);
            assertThat(response.filledSeats()).isZero();
        }

        @Test
        void poolWithoutHostelIsCreatedWithoutLookingOneUp() {
            when(poolStrategyFactory.getStrategy(PoolType.TRANSPORT)).thenReturn(strategy);

            PoolResponse response = poolService.createPool(createRequest(null, 4, true));

            ArgumentCaptor<Pool> savedPool = ArgumentCaptor.forClass(Pool.class);
            verify(poolRepository).save(savedPool.capture());
            assertThat(savedPool.getValue().getHostelHub()).isNull();
            assertThat(response.hostelHubId()).isNull();
            assertThat(response.filledSeats()).isEqualTo(1);
            verify(hostelRepository, never()).findByExternalId(any());
        }

        @Test
        void unknownHostelHubIsNotFoundAndNothingIsSaved() {
            when(poolStrategyFactory.getStrategy(PoolType.TRANSPORT)).thenReturn(strategy);
            when(hostelRepository.findByExternalId(hubExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> poolService.createPool(createRequest(true)))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .extracting("resourceName").isEqualTo("HOSTEL_HUB");
            verify(poolRepository, never()).save(any());
        }
    }

    @Nested
    class GetPool {

        @Test
        void returnsPoolWithDetails() {
            Pool pool = openPool(4, 1);
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(pool));
            when(poolStrategyFactory.getStrategy(PoolType.TRANSPORT)).thenReturn(strategy);
            when(strategy.getDetailsResponse(pool)).thenReturn(details);

            PoolResponse response = poolService.getPool(poolExternalId);

            assertThat(response.externalId()).isEqualTo(poolExternalId);
            assertThat(response.hostelHubId()).isEqualTo(hubExternalId);
            assertThat(response.availableSeats()).isEqualTo(3);
            assertThat(response.details()).isSameAs(details);
        }

        @Test
        void poolWithoutHubHasNullHubId() {
            Pool pool = openPool(4, 1);
            pool.setHostelHub(null);
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(pool));
            when(poolStrategyFactory.getStrategy(PoolType.TRANSPORT)).thenReturn(strategy);

            assertThat(poolService.getPool(poolExternalId).hostelHubId()).isNull();
        }

        @Test
        void unknownPoolIsNotFound() {
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> poolService.getPool(poolExternalId))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .extracting("resourceName").isEqualTo("POOL");
        }
    }

    @Nested
    class JoinPool {

        @Test
        void newPassengerJoinsAsPending() {
            Pool pool = openPool(4, 1);
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(pool));
            when(poolMemberRepository.findByPoolIdAndPassengerId(10L, userExternalId)).thenReturn(Optional.empty());

            JoinPoolResponse response = poolService.joinPool(poolExternalId, 2);

            ArgumentCaptor<PoolMember> member = ArgumentCaptor.forClass(PoolMember.class);
            verify(poolMemberRepository).save(member.capture());
            assertThat(member.getValue().getPassengerId()).isEqualTo(userExternalId);
            assertThat(member.getValue().getRequestedSeats()).isEqualTo(2);
            assertThat(response.approvalStatus()).isEqualTo(ApprovalStatus.PENDING);
            assertThat(response.poolExternalId()).isEqualTo(poolExternalId);
            assertThat(response.requestedSeats()).isEqualTo(2);
        }

        @Test
        void newPassengerDoesNotTakeSeatsUntilApproved() {
            Pool pool = openPool(2, 1);
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(pool));

            poolService.joinPool(poolExternalId, 1);

            assertThat(pool.getFilledSeats()).isEqualTo(1);
            assertThat(pool.getStatus()).isEqualTo(PoolStatus.OPEN);
        }

        @Test
        void ownerJoinsAsConfirmedAndTakesSeats() {
            Pool pool = openPool(4, 1);
            pool.setOwnerId(userExternalId);
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(pool));

            JoinPoolResponse response = poolService.joinPool(poolExternalId, 2);

            assertThat(response.approvalStatus()).isEqualTo(ApprovalStatus.CONFIRMED);
            assertThat(pool.getFilledSeats()).isEqualTo(3);
            assertThat(pool.getStatus()).isEqualTo(PoolStatus.OPEN);
        }

        @Test
        void ownerFillingLastSeatsLocksPool() {
            Pool pool = openPool(4, 2);
            pool.setOwnerId(userExternalId);
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(pool));

            poolService.joinPool(poolExternalId, 2);

            assertThat(pool.getFilledSeats()).isEqualTo(4);
            assertThat(pool.getStatus()).isEqualTo(PoolStatus.LOCKED);
        }

        @Test
        void cancelledOwnerRejoinsAsConfirmed() {
            Pool pool = openPool(4, 1);
            pool.setOwnerId(userExternalId);
            PoolMember cancelled = PoolMember.builder().approvalStatus(ApprovalStatus.CANCELLED).build();
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(pool));
            when(poolMemberRepository.findByPoolIdAndPassengerId(10L, userExternalId)).thenReturn(Optional.of(cancelled));

            poolService.joinPool(poolExternalId, 1);

            assertThat(cancelled.getApprovalStatus()).isEqualTo(ApprovalStatus.CONFIRMED);
            assertThat(pool.getFilledSeats()).isEqualTo(2);
        }

        @Test
        void canRequestExactlyTheRemainingSeats() {
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(openPool(4, 1)));

            assertThat(poolService.joinPool(poolExternalId, 3).approvalStatus())
                    .isEqualTo(ApprovalStatus.PENDING);
        }

        @Test
        void rejectsWhenNotEnoughSeats() {
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(openPool(4, 3)));

            assertThatThrownBy(() -> poolService.joinPool(poolExternalId, 2))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Not enough seats available in the pool");
            verify(poolMemberRepository, never()).save(any());
        }

        @Test
        void rejectsWhenPoolIsNotOpen() {
            Pool pool = openPool(4, 4);
            pool.setStatus(PoolStatus.LOCKED);
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(pool));

            assertThatThrownBy(() -> poolService.joinPool(poolExternalId, 1))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Pool is not open for joining");
        }

        @Test
        void rejectsPassengerWhoAlreadyJoined() {
            PoolMember existing = PoolMember.builder().approvalStatus(ApprovalStatus.PENDING).build();
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(openPool(4, 1)));
            when(poolMemberRepository.findByPoolIdAndPassengerId(10L, userExternalId)).thenReturn(Optional.of(existing));

            assertThatThrownBy(() -> poolService.joinPool(poolExternalId, 1))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("User has already joined the pool");
        }

        @Test
        void cancelledPassengerRejoinsAsPending() {
            UUID memberExternalId = UUID.randomUUID();
            PoolMember cancelled = PoolMember.builder()
                    .externalId(memberExternalId)
                    .approvalStatus(ApprovalStatus.CANCELLED)
                    .build();
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(openPool(4, 1)));
            when(poolMemberRepository.findByPoolIdAndPassengerId(10L, userExternalId)).thenReturn(Optional.of(cancelled));

            JoinPoolResponse response = poolService.joinPool(poolExternalId, 1);

            assertThat(cancelled.getApprovalStatus()).isEqualTo(ApprovalStatus.PENDING);
            assertThat(response.poolMemberExternalId()).isEqualTo(memberExternalId);
            assertThat(response.approvalStatus()).isEqualTo(ApprovalStatus.PENDING);
            // The cancelled row is reused rather than inserting a new one, since (pool_id, passenger_id) is unique
            verify(poolMemberRepository).save(cancelled);
        }

        @Test
        void unknownPoolIsNotFound() {
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> poolService.joinPool(poolExternalId, 1))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }

    @Nested
    class Members {

        private PoolMember member(UUID passengerId, ApprovalStatus status) {
            return PoolMember.builder()
                    .externalId(UUID.randomUUID())
                    .passengerId(passengerId)
                    .requestedSeats(2)
                    .approvalStatus(status)
                    .build();
        }

        @Test
        void ownerSeesAllMembers() {
            Pool pool = openPool(4, 1);
            pool.setOwnerId(userExternalId);
            PoolMember pending = member(UUID.randomUUID(), ApprovalStatus.PENDING);
            PoolMember cancelled = member(UUID.randomUUID(), ApprovalStatus.CANCELLED);
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(pool));
            when(poolMemberRepository.findByPoolId(10L)).thenReturn(List.of(pending, cancelled));
            User pendingUser = TestSecurity.user(2L, pending.getPassengerId());
            pendingUser.setGender(Gender.FEMALE);
            when(userRepository.findAllByExternalIdIn(List.of(pending.getPassengerId(), cancelled.getPassengerId())))
                    .thenReturn(List.of(pendingUser, TestSecurity.user(3L, cancelled.getPassengerId())));

            List<PoolMemberResponse> members = poolService.getPoolMembers(poolExternalId);

            assertThat(members).extracting(PoolMemberResponse::externalId)
                    .containsExactly(pending.getExternalId(), cancelled.getExternalId());
            assertThat(members).extracting(PoolMemberResponse::username).containsExactly("user2", "user3");
            assertThat(members).extracting(PoolMemberResponse::gender).containsExactly(Gender.FEMALE, null);
            assertThat(members.getFirst()).isEqualTo(new PoolMemberResponse(
                    pending.getExternalId(), poolExternalId, pending.getPassengerId(), "user2", Gender.FEMALE,
                    ApprovalStatus.PENDING, 2));
        }

        @Test
        void memberWhoseUserIsMissingHasNullUsername() {
            Pool pool = openPool(4, 1);
            pool.setOwnerId(userExternalId);
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(pool));
            when(poolMemberRepository.findByPoolId(10L))
                    .thenReturn(List.of(member(UUID.randomUUID(), ApprovalStatus.PENDING)));
            when(userRepository.findAllByExternalIdIn(any())).thenReturn(List.of());

            PoolMemberResponse response = poolService.getPoolMembers(poolExternalId).getFirst();
            assertThat(response.username()).isNull();
            assertThat(response.gender()).isNull();
        }

        @Test
        void nonOwnerSeesOnlyConfirmedMembers() {
            PoolMember confirmed = member(UUID.randomUUID(), ApprovalStatus.CONFIRMED);
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(openPool(4, 2)));
            when(poolMemberRepository.findByPoolId(10L)).thenReturn(List.of(
                    member(UUID.randomUUID(), ApprovalStatus.PENDING),
                    confirmed,
                    member(UUID.randomUUID(), ApprovalStatus.REJECTED),
                    member(UUID.randomUUID(), ApprovalStatus.CANCELLED)));
            User confirmedUser = TestSecurity.user(2L, confirmed.getPassengerId());
            confirmedUser.setGender(Gender.MALE);
            when(userRepository.findAllByExternalIdIn(List.of(confirmed.getPassengerId())))
                    .thenReturn(List.of(confirmedUser));

            assertThat(poolService.getPoolMembers(poolExternalId))
                    .extracting(PoolMemberResponse::externalId, PoolMemberResponse::username, PoolMemberResponse::gender)
                    .containsExactly(tuple(confirmed.getExternalId(), "user2", Gender.MALE));
        }

        @Test
        void anonymousVisitorSeesOnlyConfirmedMembers() {
            TestSecurity.clear();
            PoolMember confirmed = member(UUID.randomUUID(), ApprovalStatus.CONFIRMED);
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(openPool(4, 2)));
            when(poolMemberRepository.findByPoolId(10L)).thenReturn(List.of(
                    member(UUID.randomUUID(), ApprovalStatus.PENDING), confirmed));
            User confirmedUser = TestSecurity.user(2L, confirmed.getPassengerId());
            confirmedUser.setGender(Gender.FEMALE);
            when(userRepository.findAllByExternalIdIn(List.of(confirmed.getPassengerId())))
                    .thenReturn(List.of(confirmedUser));

            // Names are public, gender is hidden from visitors who aren't logged in
            assertThat(poolService.getPoolMembers(poolExternalId))
                    .extracting(PoolMemberResponse::externalId, PoolMemberResponse::username, PoolMemberResponse::gender)
                    .containsExactly(tuple(confirmed.getExternalId(), "user2", null));
        }

        @Test
        void listingMembersOfUnknownPoolIsNotFound() {
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> poolService.getPoolMembers(poolExternalId))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .extracting("resourceName").isEqualTo("POOL");
        }

        @Test
        void passengerFindsTheirOwnMembership() {
            PoolMember mine = member(userExternalId, ApprovalStatus.CONFIRMED);
            user.setGender(Gender.NON_BINARY);
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(openPool(4, 2)));
            when(poolMemberRepository.findByPoolIdAndPassengerId(10L, userExternalId)).thenReturn(Optional.of(mine));

            assertThat(poolService.getMyMembership(poolExternalId)).isEqualTo(new PoolMemberResponse(
                    mine.getExternalId(), poolExternalId, userExternalId, "user1", Gender.NON_BINARY,
                    ApprovalStatus.CONFIRMED, 2));
        }

        @Test
        void cancelledMembershipIsStillReturned() {
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(openPool(4, 1)));
            when(poolMemberRepository.findByPoolIdAndPassengerId(10L, userExternalId))
                    .thenReturn(Optional.of(member(userExternalId, ApprovalStatus.CANCELLED)));

            assertThat(poolService.getMyMembership(poolExternalId).approvalStatus())
                    .isEqualTo(ApprovalStatus.CANCELLED);
        }

        @Test
        void userWhoNeverJoinedHasNoMembership() {
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(openPool(4, 1)));
            when(poolMemberRepository.findByPoolIdAndPassengerId(10L, userExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> poolService.getMyMembership(poolExternalId))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .extracting("resourceName").isEqualTo("POOL_MEMBER");
        }

        @Test
        void myMembershipInUnknownPoolIsNotFound() {
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> poolService.getMyMembership(poolExternalId))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .extracting("resourceName").isEqualTo("POOL");
        }
    }

    @Test
    void getPoolsMapsEachPoolWithItsDetails() {
        Pageable pageable = PageRequest.of(0, 10);
        Pool pool = openPool(4, 2);
        when(poolRepository.findPools(PoolType.TRANSPORT, PoolStatus.OPEN, pageable))
                .thenReturn(new PageImpl<>(List.of(pool), pageable, 1));
        when(poolStrategyFactory.getStrategy(PoolType.TRANSPORT)).thenReturn(strategy);
        when(strategy.getDetailsResponse(pool)).thenReturn(details);

        Page<PoolResponse> page = poolService.getPools(pageable, PoolType.TRANSPORT, PoolStatus.OPEN);

        assertThat(page.getTotalElements()).isEqualTo(1);
        PoolResponse response = page.getContent().getFirst();
        assertThat(response.externalId()).isEqualTo(poolExternalId);
        assertThat(response.availableSeats()).isEqualTo(2);
        assertThat(response.details()).isSameAs(details);
    }

    @Nested
    class Lifecycle {

        private Pool ownedPool(PoolStatus status) {
            Pool pool = openPool(4, 2);
            pool.setOwnerId(userExternalId);
            pool.setStatus(status);
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(pool));
            return pool;
        }

        private PoolMember member(ApprovalStatus status) {
            return PoolMember.builder()
                    .externalId(UUID.randomUUID())
                    .passengerId(UUID.randomUUID())
                    .requestedSeats(1)
                    .approvalStatus(status)
                    .build();
        }

        @Test
        void ownerLocksOpenPool() {
            Pool pool = ownedPool(PoolStatus.OPEN);

            assertThat(poolService.lock(poolExternalId)).isEqualTo("Pool locked successfully.");
            assertThat(pool.getStatus()).isEqualTo(PoolStatus.LOCKED);
        }

        @Test
        void ownerDepartsLockedPool() {
            Pool pool = ownedPool(PoolStatus.LOCKED);

            assertThat(poolService.depart(poolExternalId)).isEqualTo("Departure confirmed successfully.");
            assertThat(pool.getStatus()).isEqualTo(PoolStatus.DEPARTED);
        }

        @Test
        void departingOpenPoolIsInvalidTransition() {
            Pool pool = ownedPool(PoolStatus.OPEN);

            assertThatThrownBy(() -> poolService.depart(poolExternalId))
                    .isInstanceOf(InvalidStateTransitionException.class);
            assertThat(pool.getStatus()).isEqualTo(PoolStatus.OPEN);
        }

        @Test
        void lockingLockedPoolIsInvalidTransition() {
            ownedPool(PoolStatus.LOCKED);

            assertThatThrownBy(() -> poolService.lock(poolExternalId))
                    .isInstanceOf(InvalidStateTransitionException.class);
        }

        @Test
        void nonOwnerCannotChangeStatus() {
            Pool pool = openPool(4, 2);
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(pool));

            assertThatThrownBy(() -> poolService.lock(poolExternalId))
                    .isInstanceOf(ForbiddenOperationException.class)
                    .hasMessage("Only the pool owner can change the pool's status.");
            assertThat(pool.getStatus()).isEqualTo(PoolStatus.OPEN);
        }

        @Test
        void unknownPoolIsNotFound() {
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> poolService.cancel(poolExternalId))
                    .isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        void cancelCancelsPendingAndConfirmedMembersOnly() {
            Pool pool = ownedPool(PoolStatus.LOCKED);
            PoolMember pending = member(ApprovalStatus.PENDING);
            PoolMember confirmed = member(ApprovalStatus.CONFIRMED);
            PoolMember rejected = member(ApprovalStatus.REJECTED);
            PoolMember cancelled = member(ApprovalStatus.CANCELLED);
            when(poolMemberRepository.findByPoolId(10L)).thenReturn(List.of(pending, confirmed, rejected, cancelled));

            assertThat(poolService.cancel(poolExternalId)).isEqualTo("Cancellation confirmed successfully.");

            assertThat(pool.getStatus()).isEqualTo(PoolStatus.CANCELED);
            assertThat(pool.getFilledSeats()).isZero();
            assertThat(pending.getApprovalStatus()).isEqualTo(ApprovalStatus.CANCELLED);
            assertThat(confirmed.getApprovalStatus()).isEqualTo(ApprovalStatus.CANCELLED);
            assertThat(rejected.getApprovalStatus()).isEqualTo(ApprovalStatus.REJECTED);
            assertThat(cancelled.getApprovalStatus()).isEqualTo(ApprovalStatus.CANCELLED);
        }

        @Test
        void cancellingDepartedPoolLeavesMembersAlone() {
            ownedPool(PoolStatus.DEPARTED);

            assertThatThrownBy(() -> poolService.cancel(poolExternalId))
                    .isInstanceOf(InvalidStateTransitionException.class);
            verify(poolMemberRepository, never()).findByPoolId(any());
        }
    }

    @Nested
    class UpdatePool {

        private Pool ownedPool(PoolStatus status, int capacity, int filledSeats) {
            Pool pool = openPool(capacity, filledSeats);
            pool.setOwnerId(userExternalId);
            pool.setStatus(status);
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(pool));
            return pool;
        }

        private UpdatePoolRequest capacity(int capacity) {
            return new UpdatePoolRequest(capacity, null, null, null, null, null, null, null, null, null, null, null, null);
        }

        private UpdatePoolRequest pickup(String pickupLocation) {
            return new UpdatePoolRequest(null, pickupLocation, null, null, null, null, null, null, null, null, null, null, null);
        }

        private UpdatePoolRequest rename(String destination) {
            return new UpdatePoolRequest(null, null, destination, null, null, null, null, null, null, null, null, null, null);
        }

        private PoolMember member(UUID passengerId, ApprovalStatus status) {
            return PoolMember.builder().passengerId(passengerId).approvalStatus(status).requestedSeats(1).build();
        }

        @Test
        void ownerRaisesCapacityAndDetailsAreUpdated() {
            Pool pool = ownedPool(PoolStatus.OPEN, 4, 2);
            when(poolStrategyFactory.getStrategy(PoolType.TRANSPORT)).thenReturn(strategy);
            UpdatePoolRequest request = capacity(6);

            PoolResponse response = poolService.updatePool(poolExternalId, request);

            assertThat(pool.getCapacity()).isEqualTo(6);
            assertThat(pool.getStatus()).isEqualTo(PoolStatus.OPEN);
            assertThat(response.availableSeats()).isEqualTo(4);
            verify(strategy).updateDetails(pool, request);
        }

        @Test
        void loweringCapacityToFilledSeatsLocksPool() {
            Pool pool = ownedPool(PoolStatus.OPEN, 4, 2);
            when(poolStrategyFactory.getStrategy(PoolType.TRANSPORT)).thenReturn(strategy);

            poolService.updatePool(poolExternalId, capacity(2));

            assertThat(pool.getCapacity()).isEqualTo(2);
            assertThat(pool.getStatus()).isEqualTo(PoolStatus.LOCKED);
        }

        @Test
        void capacityBelowFilledSeatsIsRejected() {
            Pool pool = ownedPool(PoolStatus.OPEN, 4, 2);

            assertThatThrownBy(() -> poolService.updatePool(poolExternalId, capacity(1)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Capacity can't be below the 2 seats already taken.");
            assertThat(pool.getCapacity()).isEqualTo(4);
            verify(strategy, never()).updateDetails(any(), any());
        }

        @Test
        void capacityOfLockedPoolCantChange() {
            ownedPool(PoolStatus.LOCKED, 4, 4);

            assertThatThrownBy(() -> poolService.updatePool(poolExternalId, capacity(6)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Capacity can only be changed while the pool is open.");
        }

        @Test
        void lockedPoolCanStillEditDetails() {
            Pool pool = ownedPool(PoolStatus.LOCKED, 4, 4);
            when(poolStrategyFactory.getStrategy(PoolType.TRANSPORT)).thenReturn(strategy);
            UpdatePoolRequest request = pickup("Main gate");

            poolService.updatePool(poolExternalId, request);

            verify(strategy).updateDetails(pool, request);
        }

        @Test
        void nonOwnerCantEdit() {
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.of(openPool(4, 1)));

            assertThatThrownBy(() -> poolService.updatePool(poolExternalId, pickup("Gate")))
                    .isInstanceOf(ForbiddenOperationException.class)
                    .hasMessage("Only the pool owner can edit the pool.");
        }

        @Test
        void departedPoolCantBeEdited() {
            ownedPool(PoolStatus.DEPARTED, 4, 4);

            assertThatThrownBy(() -> poolService.updatePool(poolExternalId, pickup("Gate")))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Only open or locked pools can be edited.");
        }

        @Test
        void renameIsRejectedOnceSomeoneRequested() {
            ownedPool(PoolStatus.OPEN, 4, 1);
            when(poolMemberRepository.findByPoolId(10L)).thenReturn(List.of(
                    member(userExternalId, ApprovalStatus.CONFIRMED),
                    member(UUID.randomUUID(), ApprovalStatus.PENDING)));

            assertThatThrownBy(() -> poolService.updatePool(poolExternalId, rename("Kedarnath")))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("The destination can't be changed once someone has requested to join.");
            verify(strategy, never()).updateDetails(any(), any());
        }

        @Test
        void renameIsAllowedWhenOnlyOwnerOrInactiveMembers() {
            Pool pool = ownedPool(PoolStatus.OPEN, 4, 1);
            when(poolMemberRepository.findByPoolId(10L)).thenReturn(List.of(
                    member(userExternalId, ApprovalStatus.CONFIRMED),
                    member(UUID.randomUUID(), ApprovalStatus.REJECTED),
                    member(UUID.randomUUID(), ApprovalStatus.CANCELLED)));
            when(poolStrategyFactory.getStrategy(PoolType.TRANSPORT)).thenReturn(strategy);
            UpdatePoolRequest request = rename("Kedarnath");

            poolService.updatePool(poolExternalId, request);

            verify(strategy).updateDetails(pool, request);
        }

        @Test
        void otherTypesNameSkipsRenameCheckSoStrategyCanRejectIt() {
            Pool pool = ownedPool(PoolStatus.OPEN, 4, 1);
            when(poolStrategyFactory.getStrategy(PoolType.TRANSPORT)).thenReturn(strategy);
            UpdatePoolRequest request = new UpdatePoolRequest(
                    null, null, null, null, null, "Rafting", null, null, null, null, null, null, null);

            poolService.updatePool(poolExternalId, request);

            verify(poolMemberRepository, never()).findByPoolId(any());
            verify(strategy).updateDetails(pool, request);
        }

        @Test
        void activityLocationChangeIsRejectedWithActivityMessage() {
            Pool pool = ownedPool(PoolStatus.OPEN, 4, 2);
            pool.setType(PoolType.ACTIVITY);
            when(poolMemberRepository.findByPoolId(10L)).thenReturn(List.of(
                    member(userExternalId, ApprovalStatus.CONFIRMED),
                    member(UUID.randomUUID(), ApprovalStatus.CONFIRMED)));
            UpdatePoolRequest request = new UpdatePoolRequest(
                    null, null, null, null, null, null, "Brahmpuri", null, null, null, null, null, null);

            assertThatThrownBy(() -> poolService.updatePool(poolExternalId, request))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("The activity name and location can't be changed once someone has requested to join.");
            verify(strategy, never()).updateDetails(any(), any());
        }

        @Test
        void unknownPoolIsNotFound() {
            when(poolRepository.findByExternalId(poolExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> poolService.updatePool(poolExternalId, pickup("Gate")))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }
}
