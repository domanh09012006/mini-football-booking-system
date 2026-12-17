package com.example.minifootballbookingsystem.pitch.service;

import com.example.minifootballbookingsystem.booking.entity.BookingStatus;
import com.example.minifootballbookingsystem.booking.repository.BookingRepository;
import com.example.minifootballbookingsystem.common.exception.ConflictException;
import com.example.minifootballbookingsystem.common.exception.ResourceNotFoundException;
import com.example.minifootballbookingsystem.pitch.dto.CreatePitchRequest;
import com.example.minifootballbookingsystem.pitch.dto.OwnerPitchResponse;
import com.example.minifootballbookingsystem.pitch.dto.UpdatePitchRequest;
import com.example.minifootballbookingsystem.pitch.entity.Pitch;
import com.example.minifootballbookingsystem.pitch.repository.PitchRepository;
import com.example.minifootballbookingsystem.venue.entity.Venue;
import com.example.minifootballbookingsystem.venue.repository.VenueRepository;
import com.example.minifootballbookingsystem.venue.service.VenueAccessService;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Owner pitch management operations (list, create, update; deactivation replaces deletion).
 */
@Service
@Transactional(readOnly = true)
public class PitchService {

    public static final int MAX_PITCHES_PER_VENUE = 30;

    private final VenueAccessService venueAccessService;
    private final VenueRepository venueRepository;
    private final PitchRepository pitchRepository;
    private final BookingRepository bookingRepository;
    private final Clock clock;

    public PitchService(
        VenueAccessService venueAccessService,
        VenueRepository venueRepository,
        PitchRepository pitchRepository,
        BookingRepository bookingRepository,
        Clock clock
    ) {
        this.venueAccessService = venueAccessService;
        this.venueRepository = venueRepository;
        this.pitchRepository = pitchRepository;
        this.bookingRepository = bookingRepository;
        this.clock = clock;
    }

    public List<OwnerPitchResponse> listOwnerPitches(Long venueId, Long ownerId) {
        venueAccessService.requireOwnedVenue(venueId, ownerId);

        List<Pitch> pitches = pitchRepository.findByVenueIdOrderByNameAscIdAsc(venueId);
        Map<Long, Long> upcomingCounts = loadUpcomingCountsByPitch(venueId, Instant.now(clock));

        return pitches.stream()
            .map(pitch -> toResponse(pitch, upcomingCounts.getOrDefault(pitch.getId(), 0L)))
            .toList();
    }

    @Transactional
    public OwnerPitchResponse createPitch(Long venueId, Long ownerId, CreatePitchRequest request) {
        venueAccessService.requireOwnedVenue(venueId, ownerId);
        Venue lockedVenue = venueRepository.findByIdForUpdate(venueId)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cụm sân ID=" + venueId));

        if (pitchRepository.countByVenueId(venueId) >= MAX_PITCHES_PER_VENUE) {
            throw new ConflictException(
                "Mỗi cụm sân chỉ được tạo tối đa " + MAX_PITCHES_PER_VENUE + " sân"
            );
        }

        if (pitchRepository.existsByVenueIdAndNameIgnoreCase(venueId, request.name())) {
            throw new ConflictException("Tên sân đã tồn tại trong cụm sân này");
        }

        Pitch pitch = new Pitch();
        pitch.setVenue(lockedVenue);
        pitch.setName(request.name());
        pitch.setType(request.type());
        pitch.setActive(Boolean.TRUE);

        Pitch saved = pitchRepository.saveAndFlush(pitch);
        return toResponse(saved, 0L);
    }

    @Transactional
    public OwnerPitchResponse updatePitch(Long venueId, Long ownerId, Long pitchId, UpdatePitchRequest request) {
        venueAccessService.requireOwnedVenue(venueId, ownerId);
        venueRepository.findByIdForUpdate(venueId)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cụm sân ID=" + venueId));

        Pitch pitch = pitchRepository.findByIdAndVenueId(pitchId, venueId)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sân ID=" + pitchId + " trong cụm sân này"));

        if (pitchRepository.existsByVenueIdAndNameIgnoreCaseAndIdNot(venueId, request.name(), pitchId)) {
            throw new ConflictException("Tên sân đã tồn tại trong cụm sân này");
        }

        long upcomingBookings = bookingRepository.countByPitchIdAndStatusAndStartAtAfter(
            pitchId,
            BookingStatus.CONFIRMED,
            Instant.now(clock)
        );

        if (pitch.getType() != request.type() && upcomingBookings > 0) {
            throw new ConflictException(
                "Không thể đổi loại sân vì sân đang có " + upcomingBookings
                    + " lượt đặt sắp tới (giá đặt sân phụ thuộc vào loại sân)"
            );
        }

        pitch.setName(request.name());
        pitch.setType(request.type());
        pitch.setActive(request.active());

        Pitch saved = pitchRepository.saveAndFlush(pitch);
        return toResponse(saved, upcomingBookings);
    }

    private Map<Long, Long> loadUpcomingCountsByPitch(Long venueId, Instant now) {
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : bookingRepository.countUpcomingConfirmedGroupedByPitch(venueId, now)) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        return counts;
    }

    private static OwnerPitchResponse toResponse(Pitch pitch, long upcomingBookings) {
        return new OwnerPitchResponse(
            pitch.getId(),
            pitch.getName(),
            pitch.getType(),
            Boolean.TRUE.equals(pitch.getActive()),
            upcomingBookings
        );
    }
}
