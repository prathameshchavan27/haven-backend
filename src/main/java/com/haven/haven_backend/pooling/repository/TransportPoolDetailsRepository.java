package com.haven.haven_backend.pooling.repository;

import com.haven.haven_backend.pooling.entity.TransportPoolDetails;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TransportPoolDetailsRepository extends JpaRepository<TransportPoolDetails, Long> {
    Optional<TransportPoolDetails> findByPoolId(Long id);
}
