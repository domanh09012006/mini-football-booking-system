package com.example.minifootballbookingsystem.pitch.repository;

import com.example.minifootballbookingsystem.pitch.entity.Pitch;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository for {@link Pitch} entities.
 */
public interface PitchRepository extends JpaRepository<Pitch, Long> {

    List<Pitch> findByVenueIdOrderByIdAsc(Long venueId);

    List<Pitch> findByVenueIdAndActiveTrueOrderByIdAsc(Long venueId);
}
