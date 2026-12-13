package com.haven.haven_backend.pooling.repository;

import com.haven.haven_backend.pooling.entity.HostelHub;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HostelRepository extends JpaRepository<HostelHub, Long> {
    Optional<HostelHub> findByExternalId(UUID hostelExternalId);

    List<HostelHub> findByOwnerId(UUID ownerId);

    Optional<HostelHub> findByQrSlugKey(String qrSlugKey);
}
