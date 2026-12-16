package com.example.minifootballbookingsystem.venue.service;

import com.example.minifootballbookingsystem.common.exception.ForbiddenException;
import com.example.minifootballbookingsystem.common.exception.ResourceNotFoundException;
import com.example.minifootballbookingsystem.venue.entity.Venue;
import com.example.minifootballbookingsystem.venue.repository.VenueRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Shared ownership-verification component for owner-scoped venue resources (IDOR protection).
 *
 * <p><strong>MANDATORY CONVENTION:</strong> Every endpoint under {@code /api/owner/venues/{id}/...}
 * — both existing (venue details, venue updates, daily bookings) and future (pitches, opening
 * hours, price rules, closures, manual bookings, booking series) — MUST call
 * {@link #requireOwnedVenue(Long, Long)} before reading or mutating any data belonging to a venue.
 */
@Service
public class VenueAccessService {

    private final VenueRepository venueRepository;

    public VenueAccessService(VenueRepository venueRepository) {
        this.venueRepository = venueRepository;
    }

    /**
     * Loads a venue and verifies it is owned by {@code currentUserId}.
     *
     * @param venueId target venue ID
     * @param currentUserId authenticated user ID from JWT
     * @return the owned {@link Venue} entity
     * @throws ResourceNotFoundException (HTTP 404) if the venue does not exist
     * @throws ForbiddenException (HTTP 403) if the venue exists but belongs to another owner
     */
    @Transactional(readOnly = true)
    public Venue requireOwnedVenue(Long venueId, Long currentUserId) {
        Venue venue = venueRepository.findById(venueId)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cụm sân ID=" + venueId));
        if (!venue.getOwner().getId().equals(currentUserId)) {
            throw new ForbiddenException("Bạn không có quyền truy cập cụm sân này");
        }
        return venue;
    }
}
