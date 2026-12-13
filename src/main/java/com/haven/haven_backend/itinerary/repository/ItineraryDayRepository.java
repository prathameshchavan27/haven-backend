package com.haven.haven_backend.itinerary.repository;

import com.haven.haven_backend.itinerary.entity.ItineraryDay;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ItineraryDayRepository extends JpaRepository<ItineraryDay, Long> {
    int countByItineraryId(Long itineraryId);

    Optional<ItineraryDay> findByExternalId(UUID itineraryDayExternalId);
}
