package com.haven.haven_backend.identity.repository;

import com.haven.haven_backend.identity.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, Long> {
    @Query("SELECT u FROM User u " +
            "LEFT JOIN FETCH u.state s " +
            "LEFT JOIN FETCH s.country " +
            "LEFT JOIN FETCH u.travelTags " + // 💡 CRITICAL: Fetch the lazy element collection instantly!
            "WHERE u.externalId = :externalId")
    Optional<User> findProfileByExternalId(@Param("externalId") UUID externalId);
    Optional<User> findByEmail(String email);
    Optional<User> findByExternalId(UUID externalId);
    List<User> findAllByExternalIdIn(Collection<UUID> externalIds);
}
