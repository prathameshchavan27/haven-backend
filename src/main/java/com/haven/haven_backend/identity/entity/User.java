package com.haven.haven_backend.identity.entity;

import com.haven.haven_backend.common.entity.BaseEntity;
import com.haven.haven_backend.common.enums.Gender;
import com.haven.haven_backend.common.enums.TravelTags;
import com.haven.haven_backend.masterdata.entity.State;
import jakarta.persistence.*;
import lombok.*;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User extends BaseEntity implements UserDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Mark as unique and unmodifiable via API updates
    @Column(name = "external_id", nullable = false, unique = true, updatable = false)
    private UUID externalId;

    @Column(nullable = false, length = 50)
    private String username;

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "hometown", length = 100)
    private String hometown;

    // Optional; null for users who haven't set it
    @Enumerated(EnumType.STRING)
    @Column(name = "gender", length = 20)
    private Gender gender;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "state_id", foreignKey = @ForeignKey(name = "fk_user_state"))
    private State state; // 💡 Maps directly to the shared States master table

    @Column(name = "is_profile_complete", nullable = false, columnDefinition = "boolean default false")
    private Boolean isProfileComplete = false;

    // Maps the Enum list safely to a secondary relational table schema
    @ElementCollection(targetClass = TravelTags.class, fetch = FetchType.LAZY)
    @CollectionTable(name = "user_travel_tags", joinColumns = @JoinColumn(name = "user_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "tag_name")
    @Builder.Default
    private List<TravelTags> travelTags = new ArrayList<>();

    /**
     * JPA Lifecycle Callback
     * Automatically executed right before a new row insertion occurs.
     * Guarantees every user secures an unguessable public API identifier.
     */
    @PrePersist
    protected void onCreate() {
        if (this.externalId == null) {
            this.externalId = UUID.randomUUID();
        }
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of();
    }

    @Override
    public @Nullable String getPassword() {
        return this.passwordHash;
    }
}