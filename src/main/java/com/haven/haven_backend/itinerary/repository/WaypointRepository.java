package com.haven.haven_backend.itinerary.repository;

import com.haven.haven_backend.itinerary.entity.Waypoint;
import com.haven.haven_backend.masterdata.entity.State;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WaypointRepository extends JpaRepository<Waypoint, Long> {
   Optional<Waypoint> findByExternalId(UUID waypointExternalId);

   // Waypoints inherit visibility from their itinerary: public ones, plus the viewer's own private ones.
   // viewerId is null for anonymous callers, which matches no creator.
   @Query("SELECT w FROM Waypoint w " +
           "JOIN w.itineraryDay d " +
           "JOIN d.itinerary i " +
           "WHERE w.state = :state " +
           "AND (i.visibility = com.haven.haven_backend.common.enums.Visibility.PUBLIC OR i.creatorId = :viewerId)")
   Optional<List<Waypoint>> findVisibleByState(@Param("state") State state, @Param("viewerId") Long viewerId);
}
