package com.example.minifootballbookingsystem.booking.repository;

import com.example.minifootballbookingsystem.booking.entity.Booking;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repository for {@link Booking} entities.
 */
public interface BookingRepository extends JpaRepository<Booking, Long> {

    @Query("""
        SELECT b FROM Booking b
        JOIN FETCH b.pitch p
        WHERE b.venue.id = :venueId
          AND b.startAt < :dayEnd
          AND b.endAt > :dayStart
        ORDER BY b.startAt ASC
        """)
    List<Booking> findOverlappingInDay(
        @Param("venueId") Long venueId,
        @Param("dayStart") Instant dayStart,
        @Param("dayEnd") Instant dayEnd
    );
}
