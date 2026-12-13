package com.haven.haven_backend.pooling.repository;

import com.haven.haven_backend.common.enums.PoolStatus;
import com.haven.haven_backend.common.enums.PoolType;
import com.haven.haven_backend.pooling.dto.response.PoolResponse;
import com.haven.haven_backend.pooling.entity.Pool;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PoolRepository extends JpaRepository<Pool, Long> {

    Optional<Pool> findByExternalId(UUID poolExternalId);

    @Query("""
        SELECT p
        FROM Pool p
        WHERE (:type IS NULL OR p.type = :type) AND (:status IS NULL OR p.status = :status)
    """)
    Page<Pool> findPools(
            @Param("type") PoolType type,
            @Param("status") PoolStatus status,
            Pageable pageable
    );

    List<Pool> findByHostelHubId(Long id);
}
