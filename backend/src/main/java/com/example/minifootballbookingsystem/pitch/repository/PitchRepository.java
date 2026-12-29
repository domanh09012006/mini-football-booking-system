package com.example.minifootballbookingsystem.pitch.repository;

import com.example.minifootballbookingsystem.pitch.entity.Pitch;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repository for {@link Pitch} entities.
 */
public interface PitchRepository extends JpaRepository<Pitch, Long> {

    List<Pitch> findByVenueIdOrderByIdAsc(Long venueId);

    List<Pitch> findByVenueIdOrderByNameAscIdAsc(Long venueId);

    List<Pitch> findByVenueIdAndActiveTrueOrderByIdAsc(Long venueId);

    Optional<Pitch> findByIdAndVenueId(Long id, Long venueId);

    /**
     * Acquires a PostgreSQL {@code SELECT ... FOR UPDATE} lock on a single pitch row to serialize
     * concurrent bookings on the same pitch and prevent GiST exclusion-constraint deadlocks (40P01),
     * while preserving full parallelism across different pitches.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Pitch p WHERE p.id = :id AND p.venue.id = :venueId")
    Optional<Pitch> findByIdAndVenueIdForUpdate(@Param("id") Long id, @Param("venueId") Long venueId);

    List<Pitch> findByVenueIdAndIdIn(Long venueId, Collection<Long> ids);

    long countByVenueId(Long venueId);

    boolean existsByVenueIdAndNameIgnoreCase(Long venueId, String name);

    boolean existsByVenueIdAndNameIgnoreCaseAndIdNot(Long venueId, String name, Long id);
}
