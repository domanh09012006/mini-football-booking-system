package com.example.minifootballbookingsystem.pitch.service;

import com.example.minifootballbookingsystem.booking.repository.BookingRepository;
import com.example.minifootballbookingsystem.common.exception.FieldValidationException;
import com.example.minifootballbookingsystem.common.exception.ResourceNotFoundException;
import com.example.minifootballbookingsystem.pitch.dto.ClosureResponse;
import com.example.minifootballbookingsystem.pitch.dto.CreateClosureRequest;
import com.example.minifootballbookingsystem.pitch.dto.CreateClosuresResponse;
import com.example.minifootballbookingsystem.pitch.entity.Closure;
import com.example.minifootballbookingsystem.pitch.entity.Pitch;
import com.example.minifootballbookingsystem.pitch.repository.ClosureRepository;
import com.example.minifootballbookingsystem.pitch.repository.PitchRepository;
import com.example.minifootballbookingsystem.venue.service.VenueAccessService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Owner pitch maintenance / closure window operations.
 */
@Service
@Transactional(readOnly = true)
public class ClosureService {

    public static final Duration MAX_CLOSURE_DURATION = Duration.ofDays(365);

    private final VenueAccessService venueAccessService;
    private final PitchRepository pitchRepository;
    private final ClosureRepository closureRepository;
    private final BookingRepository bookingRepository;
    private final Clock clock;

    public ClosureService(
        VenueAccessService venueAccessService,
        PitchRepository pitchRepository,
        ClosureRepository closureRepository,
        BookingRepository bookingRepository,
        Clock clock
    ) {
        this.venueAccessService = venueAccessService;
        this.pitchRepository = pitchRepository;
        this.closureRepository = closureRepository;
        this.bookingRepository = bookingRepository;
        this.clock = clock;
    }

    public List<ClosureResponse> listClosures(Long venueId, Long ownerId, boolean includePast) {
        venueAccessService.requireOwnedVenue(venueId, ownerId);

        List<Closure> closures = includePast
            ? closureRepository.findAllByVenueId(venueId)
            : closureRepository.findActiveByVenueId(venueId, Instant.now(clock));

        return closures.stream()
            .map(ClosureService::toResponse)
            .toList();
    }

    @Transactional
    public CreateClosuresResponse createClosures(Long venueId, Long ownerId, CreateClosureRequest request) {
        venueAccessService.requireOwnedVenue(venueId, ownerId);

        Map<String, String> errors = new LinkedHashMap<>();
        if (request.pitchIds().stream().anyMatch(Objects::isNull)) {
            errors.put("pitchIds", "Danh sách sân chứa phần tử không hợp lệ");
        }

        Instant now = Instant.now(clock);
        if (!request.endAt().isAfter(request.startAt())) {
            errors.put("endAt", "Thời điểm kết thúc phải sau thời điểm bắt đầu");
        } else if (!request.endAt().isAfter(now)) {
            errors.put("endAt", "Thời điểm kết thúc phải sau thời điểm hiện tại");
        } else if (Duration.between(request.startAt(), request.endAt()).compareTo(MAX_CLOSURE_DURATION) > 0) {
            errors.put("endAt", "Khoảng đóng sân không được vượt quá 365 ngày");
        }

        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        List<Long> uniquePitchIds = request.pitchIds().stream().distinct().toList();
        List<Pitch> foundPitches = pitchRepository.findByVenueIdAndIdIn(venueId, uniquePitchIds);
        if (foundPitches.size() != uniquePitchIds.size()) {
            throw new ResourceNotFoundException("Một hoặc nhiều sân không tồn tại trong cụm sân này");
        }

        Map<Long, Pitch> pitchById = new HashMap<>();
        for (Pitch pitch : foundPitches) {
            pitchById.put(pitch.getId(), pitch);
        }

        List<Closure> toSave = new ArrayList<>(uniquePitchIds.size());
        for (Long pitchId : uniquePitchIds) {
            Closure closure = new Closure();
            closure.setPitch(pitchById.get(pitchId));
            closure.setStartAt(request.startAt());
            closure.setEndAt(request.endAt());
            closure.setReason(request.reason());
            toSave.add(closure);
        }

        List<Closure> saved = closureRepository.saveAllAndFlush(toSave);

        Map<Long, Long> conflictByPitchId = new HashMap<>();
        for (Object[] row : bookingRepository.countOverlappingConfirmedGroupedByPitch(
            uniquePitchIds,
            request.startAt(),
            request.endAt()
        )) {
            conflictByPitchId.put((Long) row[0], (Long) row[1]);
        }

        List<CreateClosuresResponse.PitchBookingConflict> conflicts = new ArrayList<>(uniquePitchIds.size());
        long totalConflicts = 0L;
        for (Long pitchId : uniquePitchIds) {
            Pitch pitch = pitchById.get(pitchId);
            long count = conflictByPitchId.getOrDefault(pitchId, 0L);
            totalConflicts += count;
            conflicts.add(new CreateClosuresResponse.PitchBookingConflict(pitch.getId(), pitch.getName(), count));
        }

        List<ClosureResponse> closureResponses = saved.stream()
            .map(ClosureService::toResponse)
            .toList();

        return new CreateClosuresResponse(closureResponses, conflicts, totalConflicts);
    }

    @Transactional
    public void deleteClosure(Long venueId, Long ownerId, Long closureId) {
        venueAccessService.requireOwnedVenue(venueId, ownerId);

        Closure closure = closureRepository.findByIdAndPitchVenueId(closureId, venueId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "Không tìm thấy khoảng đóng sân ID=" + closureId + " trong cụm sân này"
            ));
        closureRepository.delete(closure);
    }

    private static ClosureResponse toResponse(Closure closure) {
        return new ClosureResponse(
            closure.getId(),
            closure.getPitch().getId(),
            closure.getPitch().getName(),
            closure.getStartAt(),
            closure.getEndAt(),
            closure.getReason()
        );
    }
}
