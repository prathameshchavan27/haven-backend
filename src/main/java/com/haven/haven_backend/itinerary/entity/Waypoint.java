package com.haven.haven_backend.itinerary.entity;

import com.haven.haven_backend.common.entity.BaseEntity;
import com.haven.haven_backend.masterdata.entity.State;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "waypoints")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Waypoint extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "external_id", nullable = false, unique = true, updatable = false)
    private UUID externalId;

    // Linking this specific stop to its respective day container
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "itinerary_day_id", nullable = false)
    private ItineraryDay itineraryDay;

    @Column(name = "location_name", nullable = false, length = 150)
    private String locationName;

    @Column(name = "map_url", length = 500)
    private String mapUrl;

    @Column(name = "sequence_position", nullable = false)
    private int sequencePosition;

    @Column(name = "time_window", length = 50)
    private String timeWindow;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "state_id", foreignKey = @ForeignKey(name = "fk_waypoint_state"))
    private State state;

    @Column(nullable = false)
    private String city;

    private String imgUrl;

    // Your JSONB mapping is perfect for capturing arbitrary metadata/nested notes
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "activity_notes", columnDefinition = "jsonb")
    private Map<String, Object> activityNotes;

    @PrePersist
    protected void onCreate() {
        if (this.externalId == null) {
            this.externalId = UUID.randomUUID();
        }
    }
}