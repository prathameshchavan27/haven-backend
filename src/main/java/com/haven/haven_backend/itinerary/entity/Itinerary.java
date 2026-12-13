package com.haven.haven_backend.itinerary.entity;

import com.haven.haven_backend.common.entity.BaseEntity;
import com.haven.haven_backend.common.enums.Visibility;
import com.haven.haven_backend.masterdata.entity.State;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "itineraries")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Itinerary extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "external_id", nullable = false, unique = true, updatable = false)
    private UUID externalId;

    @Column(name = "creator_id", nullable = false)
    private Long creatorId;

    @Column(nullable = false, length = 100)
    private String title;

    // Use columnDefinition = "TEXT" so users aren't cut off by short character limits
    @Column(length = 150)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Visibility visibility;

    @Column(name = "source_itinerary_id")
    private Long sourceItineraryId;

    private String imgUrl;

    @Builder.Default
    @Column(name = "total_clones_count", nullable = false)
    private Long totalClonesCount = 0L;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "state_id", foreignKey = @ForeignKey(name = "fk_itinerary_state"))
    private State state;

    @OneToMany(mappedBy = "itinerary", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("dayNumber ASC") // Keeps days sorted chronologically out of the DB
    @Fetch(FetchMode.SUBSELECT)
    @Builder.Default
    private Set<ItineraryDay> days = new LinkedHashSet<>();

    @PrePersist
    protected void onCreate() {
        if (this.externalId == null) {
            this.externalId = UUID.randomUUID();
        }
        if (this.totalClonesCount == null) {
            this.totalClonesCount = 0L;
        }
    }
}