package com.haven.haven_backend.pooling.service.impl;

import com.haven.haven_backend.common.enums.ApprovalStatus;
import com.haven.haven_backend.common.enums.PoolStatus;
import com.haven.haven_backend.common.exceptions.ForbiddenOperationException;
import com.haven.haven_backend.common.exceptions.InvalidStateTransitionException;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.pooling.entity.Pool;
import com.haven.haven_backend.pooling.entity.PoolMember;
import com.haven.haven_backend.pooling.repository.PoolMemberRepository;
import com.haven.haven_backend.pooling.repository.PoolRepository;
import com.haven.haven_backend.pooling.strategy.PoolStateMachine;
import com.haven.haven_backend.support.TestSecurity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PoolMemberServiceImplTest {

    @Mock private PoolMemberRepository poolMemberRepository;
    @Mock private PoolRepository poolRepository;

    private PoolMemberServiceImpl service;

    private final UUID ownerId = UUID.randomUUID();
    private final UUID passengerId = UUID.randomUUID();
    private final UUID memberExternalId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new PoolMemberServiceImpl(poolMemberRepository, poolRepository, new PoolStateMachine());
    }

    @AfterEach
    void tearDown() {
        TestSecurity.clear();
    }

    private Pool pool(PoolStatus status, int capacity, int filledSeats) {
        return Pool.builder()
                .id(10L)
                .ownerId(ownerId)
                .status(status)
                .capacity(capacity)
                .filledSeats(filledSeats)
                .build();
    }

    private PoolMember member(Pool pool, ApprovalStatus status, int seats) {
        PoolMember member = PoolMember.builder()
                .externalId(memberExternalId)
                .pool(pool)
                .passengerId(passengerId)
                .requestedSeats(seats)
                .approvalStatus(status)
                .build();
        when(poolMemberRepository.findByExternalId(memberExternalId)).thenReturn(Optional.of(member));
        return member;
    }

    private void signInAs(UUID externalId) {
        TestSecurity.authenticateAs(TestSecurity.user(1L, externalId));
    }

    @Nested
    class Approve {

        @Test
        void ownerApprovesPendingMemberAndSeatsAreTaken() {
            Pool pool = pool(PoolStatus.OPEN, 4, 1);
            PoolMember member = member(pool, ApprovalStatus.PENDING, 2);
            signInAs(ownerId);

            assertThat(service.approvePoolMember(memberExternalId)).isEqualTo("Pool member approved successfully");

            assertThat(member.getApprovalStatus()).isEqualTo(ApprovalStatus.CONFIRMED);
            assertThat(pool.getFilledSeats()).isEqualTo(3);
            assertThat(pool.getStatus()).isEqualTo(PoolStatus.OPEN);
            verify(poolMemberRepository).save(member);
            verify(poolRepository).save(pool);
        }

        @Test
        void approvalThatFillsThePoolLocksIt() {
            Pool pool = pool(PoolStatus.OPEN, 4, 2);
            member(pool, ApprovalStatus.PENDING, 2);
            signInAs(ownerId);

            service.approvePoolMember(memberExternalId);

            assertThat(pool.getFilledSeats()).isEqualTo(4);
            assertThat(pool.getStatus()).isEqualTo(PoolStatus.LOCKED);
        }

        @Test
        void nonOwnerIsForbidden() {
            member(pool(PoolStatus.OPEN, 4, 1), ApprovalStatus.PENDING, 1);
            signInAs(UUID.randomUUID());

            assertThatThrownBy(() -> service.approvePoolMember(memberExternalId))
                    .isInstanceOf(ForbiddenOperationException.class)
                    .hasMessage("Only the pool owner can approve pool members.");
            verify(poolRepository, never()).save(any());
        }

        @Test
        void alreadyProcessedMemberIsRejected() {
            member(pool(PoolStatus.OPEN, 4, 1), ApprovalStatus.CONFIRMED, 1);

            assertThatThrownBy(() -> service.approvePoolMember(memberExternalId))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Pool member is already processed.");
        }

        @Test
        void poolThatIsNotOpenIsRejected() {
            member(pool(PoolStatus.LOCKED, 4, 4), ApprovalStatus.PENDING, 1);
            signInAs(ownerId);

            assertThatThrownBy(() -> service.approvePoolMember(memberExternalId))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Cannot approve pool member. Pool is not open.");
        }

        @Test
        void approvalThatWouldOverfillThePoolIsRejected() {
            Pool pool = pool(PoolStatus.OPEN, 4, 3);
            member(pool, ApprovalStatus.PENDING, 2);
            signInAs(ownerId);

            assertThatThrownBy(() -> service.approvePoolMember(memberExternalId))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Not enough seats available in the pool.");
            assertThat(pool.getFilledSeats()).isEqualTo(3);
        }

        @Test
        void unknownMemberIsNotFound() {
            when(poolMemberRepository.findByExternalId(memberExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.approvePoolMember(memberExternalId))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .extracting("resourceName").isEqualTo("POOL_MEMBER");
        }
    }

    @Nested
    class Cancel {

        @Test
        void passengerCancelsPendingRequestWithoutChangingSeats() {
            Pool pool = pool(PoolStatus.OPEN, 4, 1);
            PoolMember member = member(pool, ApprovalStatus.PENDING, 2);
            signInAs(passengerId);

            assertThat(service.cancelPoolMember(memberExternalId)).isEqualTo("Pool member cancelled successfully");

            assertThat(member.getApprovalStatus()).isEqualTo(ApprovalStatus.CANCELLED);
            assertThat(pool.getFilledSeats()).isEqualTo(1);
            assertThat(pool.getStatus()).isEqualTo(PoolStatus.OPEN);
        }

        @Test
        void confirmedPassengerLeavingLockedPoolFreesSeatsAndReopensIt() {
            Pool pool = pool(PoolStatus.LOCKED, 4, 4);
            PoolMember member = member(pool, ApprovalStatus.CONFIRMED, 2);
            signInAs(passengerId);

            service.cancelPoolMember(memberExternalId);

            assertThat(member.getApprovalStatus()).isEqualTo(ApprovalStatus.CANCELLED);
            assertThat(pool.getFilledSeats()).isEqualTo(2);
            assertThat(pool.getStatus()).isEqualTo(PoolStatus.OPEN);
        }

        @Test
        void confirmedPassengerLeavingOpenPoolFreesSeats() {
            Pool pool = pool(PoolStatus.OPEN, 4, 3);
            member(pool, ApprovalStatus.CONFIRMED, 2);
            signInAs(passengerId);

            service.cancelPoolMember(memberExternalId);

            assertThat(pool.getFilledSeats()).isEqualTo(1);
            assertThat(pool.getStatus()).isEqualTo(PoolStatus.OPEN);
        }

        @Test
        void confirmedPassengerCannotLeaveDepartedPool() {
            Pool pool = pool(PoolStatus.DEPARTED, 4, 4);
            PoolMember member = member(pool, ApprovalStatus.CONFIRMED, 2);
            signInAs(passengerId);

            assertThatThrownBy(() -> service.cancelPoolMember(memberExternalId))
                    .isInstanceOf(InvalidStateTransitionException.class);
            assertThat(pool.getFilledSeats()).isEqualTo(4);
            assertThat(member.getApprovalStatus()).isEqualTo(ApprovalStatus.CONFIRMED);
        }

        @Test
        void ownerCannotCancelTheirOwnMembership() {
            Pool pool = pool(PoolStatus.OPEN, 4, 1);
            PoolMember member = member(pool, ApprovalStatus.CONFIRMED, 1);
            member.setPassengerId(ownerId);
            signInAs(ownerId);

            assertThatThrownBy(() -> service.cancelPoolMember(memberExternalId))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Pool owner cannot cancel their own membership.");
        }

        @Test
        void anotherPassengerIsForbidden() {
            PoolMember member = member(pool(PoolStatus.OPEN, 4, 1), ApprovalStatus.PENDING, 1);
            signInAs(UUID.randomUUID());

            assertThatThrownBy(() -> service.cancelPoolMember(memberExternalId))
                    .isInstanceOf(ForbiddenOperationException.class)
                    .hasMessage("You cannot cancel another passenger's membership.");
            assertThat(member.getApprovalStatus()).isEqualTo(ApprovalStatus.PENDING);
        }

        @Test
        void alreadyCancelledMemberIsRejected() {
            member(pool(PoolStatus.OPEN, 4, 1), ApprovalStatus.CANCELLED, 1);
            signInAs(passengerId);

            assertThatThrownBy(() -> service.cancelPoolMember(memberExternalId))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Pool member is already cancelled.");
        }

        @Test
        void unknownMemberIsNotFound() {
            when(poolMemberRepository.findByExternalId(memberExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.cancelPoolMember(memberExternalId))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }

    @Nested
    class Reject {

        @Test
        void ownerRejectsPendingMemberWithoutTouchingSeats() {
            Pool pool = pool(PoolStatus.OPEN, 4, 1);
            PoolMember member = member(pool, ApprovalStatus.PENDING, 2);
            signInAs(ownerId);

            assertThat(service.rejectPoolMember(memberExternalId)).isEqualTo("Pool member rejected successfully");

            assertThat(member.getApprovalStatus()).isEqualTo(ApprovalStatus.REJECTED);
            assertThat(pool.getFilledSeats()).isEqualTo(1);
            assertThat(pool.getStatus()).isEqualTo(PoolStatus.OPEN);
        }

        @Test
        void ownerCanRejectPendingMemberOfLockedPool() {
            PoolMember member = member(pool(PoolStatus.LOCKED, 4, 4), ApprovalStatus.PENDING, 1);
            signInAs(ownerId);

            service.rejectPoolMember(memberExternalId);

            assertThat(member.getApprovalStatus()).isEqualTo(ApprovalStatus.REJECTED);
        }

        @Test
        void nonOwnerIsForbidden() {
            PoolMember member = member(pool(PoolStatus.OPEN, 4, 1), ApprovalStatus.PENDING, 1);
            signInAs(passengerId);

            assertThatThrownBy(() -> service.rejectPoolMember(memberExternalId))
                    .isInstanceOf(ForbiddenOperationException.class)
                    .hasMessage("Only the pool owner can reject pool members.");
            assertThat(member.getApprovalStatus()).isEqualTo(ApprovalStatus.PENDING);
        }

        @Test
        void nonOwnerIsForbiddenBeforePoolStatusIsRevealed() {
            member(pool(PoolStatus.DEPARTED, 4, 1), ApprovalStatus.PENDING, 1);
            signInAs(passengerId);

            assertThatThrownBy(() -> service.rejectPoolMember(memberExternalId))
                    .isInstanceOf(ForbiddenOperationException.class);
        }

        @Test
        void confirmedMemberCannotBeRejected() {
            PoolMember member = member(pool(PoolStatus.OPEN, 4, 2), ApprovalStatus.CONFIRMED, 1);
            signInAs(ownerId);

            assertThatThrownBy(() -> service.rejectPoolMember(memberExternalId))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Pool member is already processed.");
            assertThat(member.getApprovalStatus()).isEqualTo(ApprovalStatus.CONFIRMED);
        }

        @Test
        void cannotRejectOnDepartedPool() {
            member(pool(PoolStatus.DEPARTED, 4, 1), ApprovalStatus.PENDING, 1);
            signInAs(ownerId);

            assertThatThrownBy(() -> service.rejectPoolMember(memberExternalId))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Cannot reject pool member. Pool is no longer active.");
        }

        @Test
        void unknownMemberIsNotFound() {
            when(poolMemberRepository.findByExternalId(memberExternalId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.rejectPoolMember(memberExternalId))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }
}
