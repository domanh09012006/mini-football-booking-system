package com.example.minifootballbookingsystem.venue.service;

import com.example.minifootballbookingsystem.auth.entity.User;
import com.example.minifootballbookingsystem.auth.repository.UserRepository;
import com.example.minifootballbookingsystem.common.exception.ConflictException;
import com.example.minifootballbookingsystem.common.exception.ResourceNotFoundException;
import com.example.minifootballbookingsystem.common.util.PhoneNumbers;
import com.example.minifootballbookingsystem.pitch.dto.OpeningHourDto;
import com.example.minifootballbookingsystem.pitch.dto.PitchDto;
import com.example.minifootballbookingsystem.pitch.entity.OpeningHour;
import com.example.minifootballbookingsystem.pitch.entity.Pitch;
import com.example.minifootballbookingsystem.pitch.repository.OpeningHourRepository;
import com.example.minifootballbookingsystem.pitch.repository.PitchRepository;
import com.example.minifootballbookingsystem.pricing.dto.PriceRuleDto;
import com.example.minifootballbookingsystem.pricing.entity.PriceRule;
import com.example.minifootballbookingsystem.pricing.repository.PriceRuleRepository;
import com.example.minifootballbookingsystem.venue.dto.CreateVenueRequest;
import com.example.minifootballbookingsystem.venue.dto.PublicVenueResponse;
import com.example.minifootballbookingsystem.venue.dto.SlugAvailabilityResponse;
import com.example.minifootballbookingsystem.venue.dto.UpdateVenueRequest;
import com.example.minifootballbookingsystem.venue.dto.VenueResponse;
import com.example.minifootballbookingsystem.venue.entity.Venue;
import com.example.minifootballbookingsystem.venue.repository.VenueRepository;
import com.example.minifootballbookingsystem.venue.util.VenueSlugs;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business logic for owner venue CRUD and public venue lookup.
 */
@Service
@Transactional(readOnly = true)
public class VenueService {

    private static final String DEFAULT_TIMEZONE = "Asia/Ho_Chi_Minh";
    private static final int DEFAULT_SLOT_STEP_MIN = 30;
    private static final int DEFAULT_MIN_NOTICE_MIN = 60;
    private static final int DEFAULT_MAX_ADVANCE_DAYS = 30;
    private static final int DEFAULT_CANCEL_BEFORE_HOURS = 24;
    private static final int DEFAULT_MAX_PENDING_PER_PHONE = 3;

    private final VenueRepository venueRepository;
    private final UserRepository userRepository;
    private final VenueAccessService venueAccessService;
    private final PitchRepository pitchRepository;
    private final OpeningHourRepository openingHourRepository;
    private final PriceRuleRepository priceRuleRepository;
    private final Clock clock;

    public VenueService(
        VenueRepository venueRepository,
        UserRepository userRepository,
        VenueAccessService venueAccessService,
        PitchRepository pitchRepository,
        OpeningHourRepository openingHourRepository,
        PriceRuleRepository priceRuleRepository,
        Clock clock
    ) {
        this.venueRepository = venueRepository;
        this.userRepository = userRepository;
        this.venueAccessService = venueAccessService;
        this.pitchRepository = pitchRepository;
        this.openingHourRepository = openingHourRepository;
        this.priceRuleRepository = priceRuleRepository;
        this.clock = clock;
    }

    public PublicVenueResponse getPublicVenueBySlug(String slug) {
        Venue venue = venueRepository.findBySlug(slug)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cụm sân: " + slug));

        List<PitchDto> pitches = pitchRepository.findByVenueIdAndActiveTrueOrderByIdAsc(venue.getId())
            .stream()
            .map(VenueService::toPitchDto)
            .toList();
        List<OpeningHourDto> openingHours = openingHourRepository.findByVenueIdOrderByWeekdayAsc(venue.getId())
            .stream()
            .map(VenueService::toOpeningHourDto)
            .toList();
        List<PriceRuleDto> priceRules = priceRuleRepository.findByVenueIdOrderByPitchTypeAscStartTimeAsc(venue.getId())
            .stream()
            .map(VenueService::toPriceRuleDto)
            .toList();

        return new PublicVenueResponse(
            venue.getId(),
            venue.getName(),
            venue.getSlug(),
            venue.getAddress(),
            venue.getPhone(),
            venue.getTimezone(),
            venue.getSlotStepMin(),
            venue.getMinNoticeMin(),
            venue.getMaxAdvanceDays(),
            venue.getCancelBeforeHours(),
            venue.getMaxPendingPerPhone(),
            pitches,
            openingHours,
            priceRules
        );
    }

    public List<VenueResponse> getOwnerVenues(Long ownerId) {
        return venueRepository.findByOwnerIdOrderByCreatedAtAscIdAsc(ownerId)
            .stream()
            .map(VenueService::toVenueResponse)
            .toList();
    }

    public VenueResponse getOwnedVenue(Long venueId, Long ownerId) {
        Venue venue = venueAccessService.requireOwnedVenue(venueId, ownerId);
        return toVenueResponse(venue);
    }

    @Transactional
    public VenueResponse createVenue(Long ownerId, CreateVenueRequest request) {
        String normalizedSlug = VenueSlugs.normalize(request.slug());
        if (venueRepository.existsBySlug(normalizedSlug)) {
            throw new ConflictException(VenueSlugs.TAKEN_MESSAGE);
        }

        User ownerRef = userRepository.getReferenceById(ownerId);

        Venue venue = new Venue();
        venue.setOwner(ownerRef);
        venue.setName(request.name());
        venue.setSlug(normalizedSlug);
        venue.setAddress(request.address());
        venue.setPhone(PhoneNumbers.normalize(request.phone()));
        venue.setTimezone(DEFAULT_TIMEZONE);
        venue.setSlotStepMin(request.slotStepMin() != null ? request.slotStepMin() : DEFAULT_SLOT_STEP_MIN);
        venue.setMinNoticeMin(request.minNoticeMin() != null ? request.minNoticeMin() : DEFAULT_MIN_NOTICE_MIN);
        venue.setMaxAdvanceDays(request.maxAdvanceDays() != null ? request.maxAdvanceDays() : DEFAULT_MAX_ADVANCE_DAYS);
        venue.setCancelBeforeHours(
            request.cancelBeforeHours() != null ? request.cancelBeforeHours() : DEFAULT_CANCEL_BEFORE_HOURS
        );
        venue.setMaxPendingPerPhone(
            request.maxPendingPerPhone() != null ? request.maxPendingPerPhone() : DEFAULT_MAX_PENDING_PER_PHONE
        );
        venue.setCreatedAt(Instant.now(clock));

        Venue saved = venueRepository.saveAndFlush(venue);
        return toVenueResponse(saved);
    }

    @Transactional
    public VenueResponse updateVenue(Long venueId, Long ownerId, UpdateVenueRequest request) {
        Venue venue = venueAccessService.requireOwnedVenue(venueId, ownerId);

        venue.setName(request.name());
        venue.setAddress(request.address());
        venue.setPhone(PhoneNumbers.normalize(request.phone()));
        if (request.slotStepMin() != null) {
            venue.setSlotStepMin(request.slotStepMin());
        }
        if (request.minNoticeMin() != null) {
            venue.setMinNoticeMin(request.minNoticeMin());
        }
        if (request.maxAdvanceDays() != null) {
            venue.setMaxAdvanceDays(request.maxAdvanceDays());
        }
        if (request.cancelBeforeHours() != null) {
            venue.setCancelBeforeHours(request.cancelBeforeHours());
        }
        if (request.maxPendingPerPhone() != null) {
            venue.setMaxPendingPerPhone(request.maxPendingPerPhone());
        }

        Venue saved = venueRepository.saveAndFlush(venue);
        return toVenueResponse(saved);
    }

    public SlugAvailabilityResponse checkSlugAvailability(String rawSlug) {
        String normalized = VenueSlugs.normalize(rawSlug);
        if (normalized == null || normalized.isEmpty()) {
            return SlugAvailabilityResponse.unavailable(SlugAvailabilityResponse.REASON_INVALID);
        }
        if (VenueSlugs.isReserved(normalized)) {
            return SlugAvailabilityResponse.unavailable(SlugAvailabilityResponse.REASON_RESERVED);
        }
        if (!VenueSlugs.isValidFormat(normalized)) {
            return SlugAvailabilityResponse.unavailable(SlugAvailabilityResponse.REASON_INVALID);
        }
        if (venueRepository.existsBySlug(normalized)) {
            return SlugAvailabilityResponse.unavailable(SlugAvailabilityResponse.REASON_TAKEN);
        }
        return SlugAvailabilityResponse.availableSlug();
    }

    private static VenueResponse toVenueResponse(Venue venue) {
        return new VenueResponse(
            venue.getId(),
            venue.getName(),
            venue.getSlug(),
            venue.getAddress(),
            venue.getPhone(),
            venue.getTimezone(),
            venue.getSlotStepMin(),
            venue.getMinNoticeMin(),
            venue.getMaxAdvanceDays(),
            venue.getCancelBeforeHours(),
            venue.getMaxPendingPerPhone(),
            venue.getCreatedAt()
        );
    }

    private static PitchDto toPitchDto(Pitch pitch) {
        return new PitchDto(pitch.getId(), pitch.getName(), pitch.getType(), pitch.getActive());
    }

    private static OpeningHourDto toOpeningHourDto(OpeningHour oh) {
        return new OpeningHourDto(oh.getWeekday(), oh.getOpenTime(), oh.getCloseTime());
    }

    private static PriceRuleDto toPriceRuleDto(PriceRule rule) {
        List<Short> sortedWeekdays = rule.getWeekdays().stream()
            .sorted()
            .distinct()
            .toList();
        return new PriceRuleDto(
            rule.getId(),
            rule.getPitchType(),
            sortedWeekdays,
            rule.getStartTime(),
            rule.getEndTime(),
            rule.getPricePerHour(),
            rule.getLabel()
        );
    }
}
