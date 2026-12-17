package com.example.minifootballbookingsystem.pitch.repository;

import com.example.minifootballbookingsystem.pitch.entity.Pitch;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository for {@link Pitch} entities.
 */
public interface PitchRepository extends JpaRepository<Pitch, Long> {

    List<Pitch> findByVenueIdOrderByIdAsc(Long venueId);

    List<Pitch> findByVenueIdOrderByNameAscIdAsc(Long venueId);

    List<Pitch> findByVenueIdAndActiveTrueOrderByIdAsc(Long venueId);

    Optional<Pitch> findByIdAndVenueId(Long id, Long venueId);

    List<Pitch> findByVenueIdAndIdIn(Long venueId, Collection<Long> ids);

    long countByVenueId(Long venueId);

    boolean existsByVenueIdAndNameIgnoreCase(Long venueId, String name);

    boolean existsByVenueIdAndNameIgnoreCaseAndIdNot(Long venueId, String name, Long id);
}
