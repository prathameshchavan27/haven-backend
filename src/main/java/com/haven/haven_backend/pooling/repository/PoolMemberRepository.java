package com.haven.haven_backend.pooling.repository;

import com.haven.haven_backend.pooling.entity.PoolMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PoolMemberRepository extends JpaRepository<PoolMember, Long> {
    boolean existsByPoolIdAndPassengerId(Long poolId, UUID passengerId);

    Optional<PoolMember> findByExternalId(UUID poolMemberExternalId);

    Optional<PoolMember> findByPoolIdAndPassengerId(Long id, UUID externalId);

    List<PoolMember> findByPoolId(Long id);
}
