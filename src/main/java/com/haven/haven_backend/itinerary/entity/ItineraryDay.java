package com.haven.haven_backend.itinerary.entity;

import com.haven.haven_backend.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.*;

@Entity
@Table(name = "itinerary_days")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ItineraryDay extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "external_id", nullable = false, unique = true, updatable = false)
    private UUID externalId;

    // Establishing the foreign key connection to the parent itinerary
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "itinerary_id", nullable = false)
    private Itinerary itinerary;

    @Column(name = "day_number", nullable = false)
    private int dayNumber;

    private String imgUrl;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "booking_links", columnDefinition = "jsonb")
    private Map<String, Object> activityNotes;

    // Inside com.haven.haven_backend.itinerary.entity.ItineraryDay:
    @OneToMany(mappedBy = "itineraryDay", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sequencePosition ASC") // Keeps stops sorted by route order
    @Fetch(FetchMode.SUBSELECT)
    @Builder.Default
    private Set<Waypoint> waypoints = new LinkedHashSet<>();

    @PrePersist
    protected void onCreate() {
        if (this.externalId == null) {
            this.externalId = UUID.randomUUID();
        }
    }
}