package com.example.minifootballbookingsystem.pitch.repository;

import com.example.minifootballbookingsystem.pitch.entity.Closure;
import java.time.Instant;
import java.util.Collection;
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

    @Query("""
        SELECT c FROM Closure c
        JOIN FETCH c.pitch p
        WHERE p.id IN :pitchIds
          AND c.startAt < :dayEnd
          AND c.endAt > :dayStart
        """)
    List<Closure> findOverlappingByPitchIds(
        @Param("pitchIds") Collection<Long> pitchIds,
        @Param("dayStart") Instant dayStart,
        @Param("dayEnd") Instant dayEnd
    );

    Optional<Closure> findByIdAndPitchVenueId(Long id, Long venueId);

    @Query("""
        SELECT COUNT(c) > 0 FROM Closure c
        WHERE c.pitch.id = :pitchId
          AND c.startAt < :endAt
          AND c.endAt > :startAt
        """)
    boolean existsOverlappingByPitchId(
        @Param("pitchId") Long pitchId,
        @Param("startAt") Instant startAt,
        @Param("endAt") Instant endAt
    );
}
