package com.haven.haven_backend.itinerary.repository;

import com.haven.haven_backend.itinerary.entity.Itinerary;
import com.haven.haven_backend.masterdata.entity.State;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ItineraryRepository extends JpaRepository<Itinerary, Long> {
    Optional<Itinerary> findByExternalId(UUID itineraryExternalId);

    @Query("SELECT DISTINCT i FROM Itinerary i " +
            "LEFT JOIN FETCH i.days d " +
            "LEFT JOIN FETCH d.waypoints w " +  // Fixes the N+1 waypoint query
            "WHERE i.externalId = :externalId " +
            "ORDER BY d.dayNumber ASC, w.sequencePosition ASC")
    Optional<Itinerary> findByExternalIdWithDetails(@Param("externalId") UUID itineraryExternalId);

    Optional<List<Itinerary>> findByState(State s);
}
