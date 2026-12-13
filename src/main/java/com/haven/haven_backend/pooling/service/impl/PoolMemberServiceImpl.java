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

        log.info(
                "Pool owner ID: {} Current user ID: {}",
                pool.getOwnerId(),
                user.getExternalId()
        );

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

        log.info(
                "Pool loaded: version={}, filledSeats={}",
                pool.getVersion(),
                pool.getFilledSeats()
        );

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

        log.info(
                "AFTER pool update: id={}, filledSeats={}",
                pool.getId(),
                pool.getFilledSeats()
        );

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

        log.info(
                "Pool member ID: {} Current user ID: {}",
                poolMember.getPassengerId(),
                user.getExternalId()
        );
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

        log.info(
                "Pool member approval status: {}",
                poolMember.getApprovalStatus()
        );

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

        poolMember.setApprovalStatus(ApprovalStatus.CANCELLED);
        return  "Pool member cancelled successfully";
    }
}
