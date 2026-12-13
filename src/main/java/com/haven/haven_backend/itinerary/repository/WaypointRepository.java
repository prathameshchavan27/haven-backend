package com.haven.haven_backend.itinerary.repository;

import com.haven.haven_backend.itinerary.entity.Waypoint;
import com.haven.haven_backend.masterdata.entity.State;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WaypointRepository extends JpaRepository<Waypoint, Long> {
   Optional<Waypoint> findByExternalId(UUID waypointExternalId);

   Optional<List<Waypoint>> findByState(State state);
}
