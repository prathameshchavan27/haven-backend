package com.haven.haven_backend.pooling.repository;

import com.haven.haven_backend.pooling.entity.ActivityPoolDetails;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ActivityPoolDetailsRepository extends JpaRepository<ActivityPoolDetails, Long> {
    Optional<ActivityPoolDetails> findByPoolId(Long id);
}
