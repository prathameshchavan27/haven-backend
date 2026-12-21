package com.haven.haven_backend.pooling.service.impl;

import com.haven.haven_backend.common.enums.PoolEvent;
import com.haven.haven_backend.common.exceptions.ForbiddenOperationException;
import com.haven.haven_backend.common.exceptions.ResourceNotFoundException;
import com.haven.haven_backend.common.enums.ApprovalStatus;
import com.haven.haven_backend.common.enums.PoolStatus;
import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.identity.entity.User;
import com.haven.haven_backend.identity.repository.UserRepository;
import com.haven.haven_backend.pooling.dto.request.CreatePoolRequest;
import com.haven.haven_backend.pooling.dto.request.UpdatePoolRequest;
import com.haven.haven_backend.pooling.dto.response.JoinPoolResponse;
import com.haven.haven_backend.pooling.dto.response.PoolDetailsResponse;
import com.haven.haven_backend.pooling.dto.response.PoolMemberResponse;
import com.haven.haven_backend.pooling.dto.response.PoolResponse;
import com.haven.haven_backend.pooling.entity.HostelHub;
import com.haven.haven_backend.pooling.entity.Pool;
import com.haven.haven_backend.pooling.entity.PoolMember;
import com.haven.haven_backend.pooling.mapper.PoolMapper;
import com.haven.haven_backend.pooling.repository.HostelRepository;
import com.haven.haven_backend.pooling.repository.PoolMemberRepository;
import com.haven.haven_backend.pooling.repository.PoolRepository;
import com.haven.haven_backend.pooling.service.PoolService;
import com.haven.haven_backend.pooling.strategy.PoolStateMachine;
import com.haven.haven_backend.pooling.strategy.PoolStrategy;
import com.haven.haven_backend.pooling.strategy.PoolStrategyFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class PoolServiceImpl implements PoolService {
    private final PoolStrategyFactory poolStrategyFactory;
    private final PoolRepository poolRepository;
    private final HostelRepository hostelRepository;
    private final PoolMemberRepository poolMemberRepository;
    private final UserRepository userRepository;
    private final PoolStateMachine poolStateMachine;
    private final PoolMapper poolMapper;
    @Override
    @Transactional
    public PoolResponse createPool(CreatePoolRequest request) {

        PoolStrategy strategy =
                poolStrategyFactory.getStrategy(request.type());

        User user = (User) SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getPrincipal();

        // The hostel is optional; a given id must exist.
        HostelHub hostelHub = null;
        if (request.hostelHubId() != null) {
            hostelHub = hostelRepository.findByExternalId(request.hostelHubId())
                    .orElseThrow(() -> new ResourceNotFoundException("HOSTEL_HUB", request.hostelHubId()));
        }

        Pool pool = Pool.builder()
                .ownerId(user.getExternalId())
                .status(PoolStatus.OPEN)
                .capacity(request.capacity())
                .type(request.type())
                .hostelHub(hostelHub)
                .build();

        poolRepository.save(pool);

        strategy.createDetails(pool, request);

        PoolDetailsResponse details = strategy.getDetailsResponse(pool);

        if(Boolean.TRUE.equals(request.creatorJoining())) {

            PoolMember member = PoolMember.builder()
                    .pool(pool)
                    .passengerId(user.getExternalId())
                    .requestedSeats(1)
                    .approvalStatus(ApprovalStatus.CONFIRMED)
                    .build();
            poolMemberRepository.save(member);
            pool.setFilledSeats(1);
            if (pool.getFilledSeats() == pool.getCapacity()) {
                pool.setStatus(poolStateMachine.transition(pool.getStatus(), PoolEvent.POOL_BECAME_FULL));
            }
        }else {
            pool.setFilledSeats(0);
        }

        log.info("Pool created: poolId={}, type={}, hostelId={}, capacity={}, creatorJoining={}, status={}",
                pool.getExternalId(), pool.getType(), hostelHub != null ? hostelHub.getExternalId() : null,
                pool.getCapacity(),
                Boolean.TRUE.equals(request.creatorJoining()), pool.getStatus());

        return new PoolResponse(
                pool.getExternalId(),
                pool.getType(),
                pool.getOwnerId(),
                hostelHub != null ? hostelHub.getExternalId() : null,
                pool.getCapacity(),
                pool.getFilledSeats(),
                pool.getCapacity() - pool.getFilledSeats(),
                pool.getStatus(),
                details,
                pool.getCreatedAt(),
                pool.getUpdatedAt()
        );
    }

    @Override
    public PoolResponse getPool(UUID poolExternalId) {
        Pool pool = poolRepository.findByExternalId(poolExternalId)
                .orElseThrow(() -> new ResourceNotFoundException("POOL", poolExternalId));

        PoolStrategy strategy = poolStrategyFactory.getStrategy(pool.getType());

        PoolDetailsResponse details = strategy.getDetailsResponse(pool);

        return new PoolResponse(
                pool.getExternalId(),
                pool.getType(),
                pool.getOwnerId(),
                pool.getHostelHub() != null
                        ? pool.getHostelHub().getExternalId()
                        : null,
                pool.getCapacity(),
                pool.getFilledSeats(),
                pool.getCapacity() - pool.getFilledSeats(),
                pool.getStatus(),
                details,
                pool.getCreatedAt(),
                pool.getUpdatedAt()
        );
    }

    @Override
    public PoolResponse updatePool(UUID poolExternalId, UpdatePoolRequest request) {
        Pool pool = poolRepository.findByExternalId(poolExternalId)
                .orElseThrow(() -> new ResourceNotFoundException("POOL", poolExternalId));

        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof User user) || !user.getExternalId().equals(pool.getOwnerId())) {
            throw new ForbiddenOperationException("Only the pool owner can edit the pool.");
        }

        if (pool.getStatus() != PoolStatus.OPEN && pool.getStatus() != PoolStatus.LOCKED) {
            throw new IllegalStateException("Only open or locked pools can be edited.");
        }

        // People asked to join for this destination or activity, so it can't change under them.
        // The other type's fields are rejected by the strategy instead.
        boolean isTransport = pool.getType() == PoolType.TRANSPORT;
        boolean changesWhatOrWhere = isTransport
                ? request.targetDestinationName() != null
                : request.activityName() != null || request.location() != null;
        if (changesWhatOrWhere && hasOtherActiveMembers(pool)) {
            throw new IllegalStateException(isTransport
                    ? "The destination can't be changed once someone has requested to join."
                    : "The activity name and location can't be changed once someone has requested to join.");
        }

        if (request.capacity() != null && !request.capacity().equals(pool.getCapacity())) {
            if (pool.getStatus() != PoolStatus.OPEN) {
                throw new IllegalStateException("Capacity can only be changed while the pool is open.");
            }
            if (request.capacity() < pool.getFilledSeats()) {
                throw new IllegalStateException(
                        "Capacity can't be below the " + pool.getFilledSeats() + " seats already taken.");
            }
            pool.setCapacity(request.capacity());
            if (pool.getFilledSeats().equals(pool.getCapacity())) {
                pool.setStatus(poolStateMachine.transition(pool.getStatus(), PoolEvent.POOL_BECAME_FULL));
            }
        }

        PoolStrategy strategy = poolStrategyFactory.getStrategy(pool.getType());
        strategy.updateDetails(pool, request);

        log.info("Pool updated: poolId={}, capacity={}, status={}",
                pool.getExternalId(), pool.getCapacity(), pool.getStatus());

        return getPool(poolExternalId);
    }

    private boolean hasOtherActiveMembers(Pool pool) {
        return poolMemberRepository.findByPoolId(pool.getId()).stream()
                .anyMatch(member -> !member.getPassengerId().equals(pool.getOwnerId())
                        && (member.getApprovalStatus() == ApprovalStatus.PENDING
                        || member.getApprovalStatus() == ApprovalStatus.CONFIRMED));
    }

    @Override
    public JoinPoolResponse joinPool(UUID poolExternalId, Integer requestedSeats) {
        if (requestedSeats == null || requestedSeats < 1) {
            throw new IllegalArgumentException("requestedSeats must be at least 1");
        }

        Pool pool = poolRepository.findByExternalId(poolExternalId)
                .orElseThrow(() -> new ResourceNotFoundException("POOL", poolExternalId));

        if (pool.getStatus() != PoolStatus.OPEN) {
            throw new IllegalStateException("Pool is not open for joining");
        }

        User user = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();

        PoolMember existing =
                poolMemberRepository.findByPoolIdAndPassengerId(pool.getId(), user.getExternalId()).orElse(null);

        if (existing!=null && existing.getApprovalStatus() != ApprovalStatus.CANCELLED) {
            throw new IllegalStateException("User has already joined the pool");
        }

        if (pool.getCapacity() - pool.getFilledSeats() < requestedSeats) {
            throw new IllegalStateException("Not enough seats available in the pool");
        }

        // The owner can't approve their own request, so they are confirmed straight away.
        boolean isOwner = pool.getOwnerId().equals(user.getExternalId());
        ApprovalStatus status = isOwner ? ApprovalStatus.CONFIRMED : ApprovalStatus.PENDING;

        PoolMember member;
        if (existing != null) {
            // Rejoining after a cancellation: reuse the row, because (pool_id, passenger_id) is unique.
            member = existing;
            member.setRequestedSeats(requestedSeats);
            member.setApprovalStatus(status);
        } else {
            member = PoolMember.builder()
                    .pool(pool)
                    .passengerId(user.getExternalId())
                    .requestedSeats(requestedSeats)
                    .approvalStatus(status)
                    .build();
        }
        poolMemberRepository.save(member);

        if (isOwner) {
            pool.setFilledSeats(pool.getFilledSeats() + requestedSeats);
            if (pool.getFilledSeats() == pool.getCapacity()) {
                pool.setStatus(poolStateMachine.transition(pool.getStatus(), PoolEvent.POOL_BECAME_FULL));
            }
        }

        log.info("Join requested: poolId={}, memberId={}, seats={}, status={}, poolStatus={}, rejoin={}",
                pool.getExternalId(), member.getExternalId(), requestedSeats, status, pool.getStatus(),
                existing != null);

        return new JoinPoolResponse(
                member.getExternalId(),
                pool.getExternalId(),
                member.getRequestedSeats(),
                member.getApprovalStatus()
        );
    }

    @Override
    public String lock(UUID poolExternalId) {
        transitionAsOwner(poolExternalId, PoolEvent.OWNER_LOCKED);
        return "Pool locked successfully.";
    }

    @Override
    public String depart(UUID poolExternalId) {
        transitionAsOwner(poolExternalId, PoolEvent.OWNER_CONFIRMED_DEPARTURE);
        return "Departure confirmed successfully.";
    }

    @Override
    public String cancel(UUID poolExternalId) {
        Pool pool = transitionAsOwner(poolExternalId, PoolEvent.OWNER_CANCELED);

        List<PoolMember> activeMembers = poolMemberRepository.findByPoolId(pool.getId()).stream()
                .filter(member -> member.getApprovalStatus() == ApprovalStatus.PENDING
                        || member.getApprovalStatus() == ApprovalStatus.CONFIRMED)
                .toList();
        activeMembers.forEach(member -> member.setApprovalStatus(ApprovalStatus.CANCELLED));
        // No member holds a seat once the pool is cancelled
        pool.setFilledSeats(0);

        log.info("Pool members cancelled with pool: poolId={}, count={}", pool.getExternalId(), activeMembers.size());
        return "Cancellation confirmed successfully.";
    }

    // Loads the pool, checks the caller owns it and applies the event; the state machine rejects invalid moves.
    private Pool transitionAsOwner(UUID poolExternalId, PoolEvent event) {
        Pool pool = poolRepository.findByExternalId(poolExternalId)
                .orElseThrow(() -> new ResourceNotFoundException("POOL", poolExternalId));

        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof User user) || !user.getExternalId().equals(pool.getOwnerId())) {
            throw new ForbiddenOperationException("Only the pool owner can change the pool's status.");
        }

        PoolStatus previousStatus = pool.getStatus();
        pool.setStatus(poolStateMachine.transition(previousStatus, event));
        log.info("Pool status changed: poolId={}, event={}, {} -> {}",
                pool.getExternalId(), event, previousStatus, pool.getStatus());
        return pool;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PoolResponse> getPools(
            Pageable pageable,
            PoolType type,
            PoolStatus status
    ) {


        Page<Pool> pools = poolRepository.findPools(type, status, pageable);

        return pools.map(pool -> {

            PoolDetailsResponse details = poolStrategyFactory
                    .getStrategy(pool.getType())
                    .getDetailsResponse(pool);

            return new PoolResponse(
                    pool.getExternalId(),
                    pool.getType(),
                    pool.getOwnerId(),
                    pool.getHostelHub() != null
                            ? pool.getHostelHub().getExternalId()
                            : null,
                    pool.getCapacity(),
                    pool.getFilledSeats(),
                    pool.getCapacity() - pool.getFilledSeats(),
                    pool.getStatus(),
                    details,
                    pool.getCreatedAt(),
                    pool.getUpdatedAt()
            );
        });
    }

    @Override
    public List<PoolMemberResponse> getPoolMembers(UUID poolExternalId) {

        Pool pool = poolRepository.findByExternalId(poolExternalId)
                .orElseThrow(() -> new ResourceNotFoundException("POOL", poolExternalId));

        // Anyone can see who is travelling; only the owner also sees pending, rejected and cancelled requests.
        var auth = SecurityContextHolder.getContext().getAuthentication();
        User viewer = auth != null && auth.getPrincipal() instanceof User user ? user : null;
        boolean isOwner = viewer != null && viewer.getExternalId().equals(pool.getOwnerId());

        List<PoolMember> members = poolMemberRepository.findByPoolId(pool.getId()).stream()
                .filter(member -> isOwner || member.getApprovalStatus() == ApprovalStatus.CONFIRMED)
                .toList();

        // One query for all passengers instead of one per member
        Map<UUID, User> passengers = userRepository
                .findAllByExternalIdIn(members.stream().map(PoolMember::getPassengerId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(User::getExternalId, Function.identity()));

        // The list is public, so gender is only shown to logged-in users
        boolean showGender = viewer != null;
        return members.stream()
                .map(member -> toPoolMemberResponse(
                        member, poolExternalId, passengers.get(member.getPassengerId()), showGender))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PoolMemberResponse getMyMembership(UUID poolExternalId) {

        Pool pool = poolRepository.findByExternalId(poolExternalId)
                .orElseThrow(() -> new ResourceNotFoundException("POOL", poolExternalId));

        User user = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();

        PoolMember member = poolMemberRepository.findByPoolIdAndPassengerId(pool.getId(), user.getExternalId())
                .orElseThrow(() -> new ResourceNotFoundException("POOL_MEMBER", poolExternalId));

        return toPoolMemberResponse(member, poolExternalId, user, true);
    }

    // passenger is null if the member's user account no longer exists
    private PoolMemberResponse toPoolMemberResponse(
            PoolMember member, UUID poolExternalId, User passenger, boolean showGender) {
        return new PoolMemberResponse(
                member.getExternalId(),
                poolExternalId,
                member.getPassengerId(),
                passenger != null ? passenger.getUsername() : null,
                passenger != null && showGender ? passenger.getGender() : null,
                member.getApprovalStatus(),
                member.getRequestedSeats()
        );
    }
}
