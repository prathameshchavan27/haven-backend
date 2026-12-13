package com.haven.haven_backend.pooling.entity;

import com.haven.haven_backend.common.entity.BaseEntity;
import com.haven.haven_backend.common.enums.PoolStatus;
import com.haven.haven_backend.common.enums.PoolType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;
@Entity
@Table(name = "pools")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Pool extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "external_id", nullable = false, unique = true, updatable = false)
    private UUID externalId;

    @Enumerated(EnumType.STRING)
    @Column(name = "pool_type", nullable = false, length = 20)
    private PoolType type;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private UUID ownerId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hostel_hub_id")
    private HostelHub hostelHub;

    @Column(name = "capacity", nullable = false)
    private Integer capacity;

    @Column(name = "filled_seats", nullable = false)
    private Integer filledSeats;

    @Enumerated(EnumType.STRING)
    @Column(name = "pool_status", nullable = false, length = 20)
    private PoolStatus status;

    @Version
    @Column(nullable = false)
    private Integer version;

    @PrePersist
    protected void onCreate() {
        if (this.externalId == null) {
            this.externalId = UUID.randomUUID();
        }

        if (this.filledSeats == null) {
            this.filledSeats = 1;
        }

        if (this.getCreatedAt() == null) {
            this.setCreatedAt(LocalDateTime.now());
        }
    }
}