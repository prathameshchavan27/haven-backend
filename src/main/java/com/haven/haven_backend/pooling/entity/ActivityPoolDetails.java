package com.haven.haven_backend.pooling.entity;

import com.haven.haven_backend.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "activity_pool_details")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ActivityPoolDetails extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pool_id", nullable = false, unique = true)
    private Long poolId;

    @Column(name = "activity_name", nullable = false, length = 150)
    private String activityName;

    // Where the activity happens; the waypoint's name when one is linked and no location is given
    @Column(name = "location", nullable = false, length = 150)
    private String location;

    // Null when the activity isn't in an itinerary
    @Column(name = "target_waypoint_id")
    private Long targetWaypointId;

    @Column(name = "meeting_point", length = 150)
    private String meetingPoint;

    @Column(name = "activity_time", nullable = false)
    private LocalDateTime activityTime;

    @Column(name = "duration_minutes")
    private Integer durationMinutes;

    // Informational only, in INR; Haven doesn't handle payments
    @Column(name = "price_per_person", precision = 10, scale = 2)
    private BigDecimal pricePerPerson;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "booking_url", length = 500)
    private String bookingUrl;
}
