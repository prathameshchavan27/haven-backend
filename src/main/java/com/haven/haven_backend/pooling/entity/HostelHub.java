package com.haven.haven_backend.pooling.entity;

import com.haven.haven_backend.common.entity.BaseEntity;
import com.haven.haven_backend.common.enums.HostelStatus;
import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;

@Entity
@Table(name = "hostel_hubs")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class HostelHub extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "external_id", nullable = false, unique = true, updatable = false)
    private UUID externalId;

    @Column(name = "hostel_name", nullable = false, length = 100)
    private String hostelName;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private UUID ownerId;

    @Column(name = "city_location", nullable = false, length = 50)
    private String cityLocation;

    // The unique key embedded in the physical wall QR code (e.g., "gokarna-beach-vault")
    @Column(name = "qr_slug_key", nullable = false, unique = true, length = 100)
    private String qrSlugKey;

    @Column(name = "status", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private HostelStatus status;

    @PrePersist
    protected void onCreate() {
        if (this.externalId == null) {
            this.externalId = UUID.randomUUID();
        }
    }
}