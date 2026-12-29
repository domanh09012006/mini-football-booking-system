package com.example.minifootballbookingsystem.pitch.repository;

import com.example.minifootballbookingsystem.pitch.entity.OpeningHour;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository for {@link OpeningHour} entities.
 */
public interface OpeningHourRepository extends JpaRepository<OpeningHour, Long> {

    List<OpeningHour> findByVenueIdOrderByWeekdayAsc(Long venueId);

    Optional<OpeningHour> findByVenueIdAndWeekday(Long venueId, Short weekday);

    void deleteByVenueId(Long venueId);
}
