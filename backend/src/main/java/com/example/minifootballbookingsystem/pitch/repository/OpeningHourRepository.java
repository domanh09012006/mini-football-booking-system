package com.example.minifootballbookingsystem.pitch.repository;

import com.example.minifootballbookingsystem.pitch.entity.OpeningHour;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository for {@link OpeningHour} entities.
 */
public interface OpeningHourRepository extends JpaRepository<OpeningHour, Long> {

    List<OpeningHour> findByVenueIdOrderByWeekdayAsc(Long venueId);

    void deleteByVenueId(Long venueId);
}
