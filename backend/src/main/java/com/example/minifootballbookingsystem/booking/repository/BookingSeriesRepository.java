package com.example.minifootballbookingsystem.booking.repository;

import com.example.minifootballbookingsystem.booking.entity.BookingSeries;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository for {@link BookingSeries} entities.
 */
public interface BookingSeriesRepository extends JpaRepository<BookingSeries, Long> {
}
