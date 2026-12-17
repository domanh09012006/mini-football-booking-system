package com.example.minifootballbookingsystem.pitch.repository;

import com.example.minifootballbookingsystem.pitch.entity.Closure;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repository for {@link Closure} entities.
 */
public interface ClosureRepository extends JpaRepository<Closure, Long> {

    @Query("""
        SELECT c FROM Closure c
        JOIN FETCH c.pitch p
        WHERE p.venue.id = :venueId
          AND c.endAt >= :now
        ORDER BY c.startAt ASC, c.id ASC
        """)
    List<Closure> findActiveByVenueId(
        @Param("venueId") Long venueId,
        @Param("now") Instant now
    );

    @Query("""
        SELECT c FROM Closure c
        JOIN FETCH c.pitch p
        WHERE p.venue.id = :venueId
        ORDER BY c.startAt ASC, c.id ASC
        """)
    List<Closure> findAllByVenueId(@Param("venueId") Long venueId);

    Optional<Closure> findByIdAndPitchVenueId(Long id, Long venueId);
}
