package com.example.minifootballbookingsystem.venue.repository;

import com.example.minifootballbookingsystem.venue.entity.Venue;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository for {@link Venue} entities.
 */
public interface VenueRepository extends JpaRepository<Venue, Long> {

    Optional<Venue> findBySlug(String slug);

    boolean existsBySlug(String slug);

    List<Venue> findByOwnerIdOrderByCreatedAtAscIdAsc(Long ownerId);
}
