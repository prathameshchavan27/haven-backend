package com.haven.haven_backend.pooling.service.impl;

import com.haven.haven_backend.common.exceptions.ForbiddenOperationException;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.common.enums.ApprovalStatus;
import com.haven.haven_backend.common.enums.PoolEvent;
import com.haven.haven_backend.common.enums.PoolStatus;
import com.haven.haven_backend.identity.entity.User;
import com.haven.haven_backend.pooling.entity.Pool;
import com.haven.haven_backend.pooling.entity.PoolMember;
import com.haven.haven_backend.pooling.repository.PoolMemberRepository;
import com.haven.haven_backend.pooling.repository.PoolRepository;
import com.haven.haven_backend.pooling.service.PoolMemberService;
import com.haven.haven_backend.pooling.strategy.PoolStateMachine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.parameters.P;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional
@Slf4j
@RequiredArgsConstructor
public class PoolMemberServiceImpl implements PoolMemberService {
    private final PoolMemberRepository poolMemberRepository;
    private final PoolRepository poolRepository;
    private final PoolStateMachine poolStateMachine;

    @Override
    @Transactional
    public String approvePoolMember(UUID poolMemberExternalId) {
        PoolMember poolMember = poolMemberRepository
                .findByExternalId(poolMemberExternalId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("POOL_MEMBER", poolMemberExternalId));

        if (poolMember.getApprovalStatus() != ApprovalStatus.PENDING) {
            throw new IllegalStateException(
                    "Pool member is already processed."
            );
        }

        Pool pool = poolMember.getPool();

        User user = (User) SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getPrincipal();

        if (!pool.getOwnerId().equals(user.getExternalId())) {
            throw new ForbiddenOperationException(
                    "Only the pool owner can approve pool members."
            );
        }

        if (pool.getStatus() != PoolStatus.OPEN) {
            throw new IllegalStateException(
                    "Cannot approve pool member. Pool is not open."
            );
        }

        int requestedSeats = poolMember.getRequestedSeats();

        if (pool.getFilledSeats() + requestedSeats > pool.getCapacity()) {
            throw new IllegalStateException(
                    "Not enough seats available in the pool."
            );
        }

        poolMember.setApprovalStatus(ApprovalStatus.CONFIRMED);

        pool.setFilledSeats(
                pool.getFilledSeats() + requestedSeats
        );

        if(pool.getFilledSeats() == pool.getCapacity()) {
            PoolStatus nextStatus = poolStateMachine.transition(
                    pool.getStatus(),
                    PoolEvent.POOL_BECAME_FULL
            );
            pool.setStatus(nextStatus);
        }

        log.info("Pool member approved: memberId={}, poolId={}, seats={}/{}, poolStatus={}",
                poolMember.getExternalId(), pool.getExternalId(),
                pool.getFilledSeats(), pool.getCapacity(), pool.getStatus());

        poolMemberRepository.save(poolMember);
        poolRepository.save(pool);

        return "Pool member approved successfully";
    }

    @Override
    public String cancelPoolMember(UUID poolMemberExternalId) {
        PoolMember poolMember = poolMemberRepository
                .findByExternalId(poolMemberExternalId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("POOL_MEMBER", poolMemberExternalId));

        User user = (User) SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getPrincipal();

        Pool pool = poolMember.getPool();

        if(pool.getOwnerId().equals(poolMember.getPassengerId())) {
            throw new IllegalStateException(
                    "Pool owner cannot cancel their own membership."
            );
        }

        if(!poolMember.getPassengerId().equals(user.getExternalId())) {
            throw new ForbiddenOperationException(
                    "You cannot cancel another passenger's membership."
            );
        }


        if(poolMember.getApprovalStatus().equals(ApprovalStatus.CANCELLED)) {
            throw new IllegalStateException(
                    "Pool member is already cancelled."
            );
        }

        if(poolMember.getApprovalStatus() == ApprovalStatus.CONFIRMED) {
            // An OPEN pool stays OPEN; any other status must allow MEMBER_CANCELED (LOCKED -> OPEN).
            if(pool.getStatus() != PoolStatus.OPEN) {
                PoolStatus nextStatus = poolStateMachine.transition(
                        pool.getStatus(),
                        PoolEvent.MEMBER_CANCELED
                );
                pool.setStatus(nextStatus);
            }
            pool.setFilledSeats(
                    pool.getFilledSeats() - poolMember.getRequestedSeats()
            );
        }

        log.info("Pool member cancelled: memberId={}, poolId={}, previousStatus={}, seats={}/{}, poolStatus={}",
                poolMember.getExternalId(), pool.getExternalId(), poolMember.getApprovalStatus(),
                pool.getFilledSeats(), pool.getCapacity(), pool.getStatus());
        poolMember.setApprovalStatus(ApprovalStatus.CANCELLED);
        return  "Pool member cancelled successfully";
    }

    @Override
    public String rejectPoolMember(UUID poolMemberExternalId) {
        PoolMember poolMember = poolMemberRepository
                .findByExternalId(poolMemberExternalId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("POOL_MEMBER", poolMemberExternalId));
        Pool pool = poolMember.getPool();

        var auth  = SecurityContextHolder.getContext().getAuthentication();
        if(auth == null || !(auth.getPrincipal() instanceof User u) || !u.getExternalId().equals(pool.getOwnerId())) {
            throw new ForbiddenOperationException(
                    "Only the pool owner can reject pool members."
            );
        }
        // LOCKED is allowed too: rejecting frees no seats, and pending requests on a locked pool can't be approved
        if(pool.getStatus() != PoolStatus.OPEN && pool.getStatus() != PoolStatus.LOCKED) {
            throw new IllegalStateException(
                    "Cannot reject pool member. Pool is no longer active."
            );
        }
        if(poolMember.getApprovalStatus() != ApprovalStatus.PENDING) {
            throw new IllegalStateException(
                    "Pool member is already processed."
            );
        }
        poolMember.setApprovalStatus(ApprovalStatus.REJECTED);
        log.info("Pool member rejected: memberId={}, poolId={}",
                poolMember.getExternalId(), pool.getExternalId());
        return "Pool member rejected successfully";
    }
}
