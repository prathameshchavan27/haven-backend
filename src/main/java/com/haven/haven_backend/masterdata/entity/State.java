package com.haven.haven_backend.masterdata.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "states",
        uniqueConstraints = @UniqueConstraint(name = "uq_state_per_country", columnNames = {"country_id", "name"})
)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class State {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id; // 💡 Changed to Integer to match your schemas

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "state_code", length = 10)
    private String stateCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "country_id", nullable = false)
    private Country country;
}