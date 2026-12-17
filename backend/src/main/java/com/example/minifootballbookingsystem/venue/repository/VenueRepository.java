package com.example.minifootballbookingsystem.venue.repository;

import com.example.minifootballbookingsystem.venue.entity.Venue;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repository for {@link Venue} entities.
 */
public interface VenueRepository extends JpaRepository<Venue, Long> {

    Optional<Venue> findBySlug(String slug);

    boolean existsBySlug(String slug);

    List<Venue> findByOwnerIdOrderByCreatedAtAscIdAsc(Long ownerId);

    /**
     * Acquires a PostgreSQL {@code SELECT ... FOR UPDATE} lock on the venue row to serialize
     * concurrent child-resource mutations (pitches, opening hours, price rules).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM Venue v WHERE v.id = :id")
    Optional<Venue> findByIdForUpdate(@Param("id") Long id);
}
