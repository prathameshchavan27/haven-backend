package com.haven.haven_backend.pooling.entity;

import com.haven.haven_backend.common.entity.BaseEntity;
import com.haven.haven_backend.common.enums.VehicleCategory;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "transport_pool_details")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class TransportPoolDetails extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pool_id", nullable = false, unique = true)
    private Long poolId;

    @Column(name = "custom_pickup_location", length = 150)
    private String customPickupLocation;

    @Column(name = "target_waypoint_id", nullable = false)
    private Long targetWaypointId;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_category", nullable = false, length = 30)
    private VehicleCategory vehicleCategory;

    @Column(name = "departure_time", nullable = false)
    private LocalDateTime departureTime;
}