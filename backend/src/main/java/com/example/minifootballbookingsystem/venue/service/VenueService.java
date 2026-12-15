package com.example.minifootballbookingsystem.venue.service;

import com.example.minifootballbookingsystem.common.exception.ForbiddenException;
import com.example.minifootballbookingsystem.common.exception.ResourceNotFoundException;
import com.example.minifootballbookingsystem.pitch.dto.OpeningHourDto;
import com.example.minifootballbookingsystem.pitch.dto.PitchDto;
import com.example.minifootballbookingsystem.pitch.entity.OpeningHour;
import com.example.minifootballbookingsystem.pitch.entity.Pitch;
import com.example.minifootballbookingsystem.pitch.repository.OpeningHourRepository;
import com.example.minifootballbookingsystem.pitch.repository.PitchRepository;
import com.example.minifootballbookingsystem.pricing.dto.PriceRuleDto;
import com.example.minifootballbookingsystem.pricing.entity.PriceRule;
import com.example.minifootballbookingsystem.pricing.repository.PriceRuleRepository;
import com.example.minifootballbookingsystem.venue.dto.OwnerVenueResponse;
import com.example.minifootballbookingsystem.venue.dto.PublicVenueResponse;
import com.example.minifootballbookingsystem.venue.entity.Venue;
import com.example.minifootballbookingsystem.venue.repository.VenueRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read and ownership-check operations for venues.
 */
@Service
@Transactional(readOnly = true)
public class VenueService {

    private final VenueRepository venueRepository;
    private final PitchRepository pitchRepository;
    private final OpeningHourRepository openingHourRepository;
    private final PriceRuleRepository priceRuleRepository;

    public VenueService(
        VenueRepository venueRepository,
        PitchRepository pitchRepository,
        OpeningHourRepository openingHourRepository,
        PriceRuleRepository priceRuleRepository
    ) {
        this.venueRepository = venueRepository;
        this.pitchRepository = pitchRepository;
        this.openingHourRepository = openingHourRepository;
        this.priceRuleRepository = priceRuleRepository;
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

    public List<OwnerVenueResponse> getOwnerVenues(Long ownerId) {
        return venueRepository.findByOwnerIdOrderByIdAsc(ownerId)
            .stream()
            .map(this::toOwnerVenueResponse)
            .toList();
    }

    public Venue requireOwnedVenue(Long venueId, Long ownerId) {
        Venue venue = venueRepository.findById(venueId)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cụm sân ID=" + venueId));
        if (!venue.getOwner().getId().equals(ownerId)) {
            throw new ForbiddenException("Bạn không có quyền truy cập cụm sân này");
        }
        return venue;
    }

    private OwnerVenueResponse toOwnerVenueResponse(Venue venue) {
        List<PitchDto> pitches = pitchRepository.findByVenueIdOrderByIdAsc(venue.getId())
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

        return new OwnerVenueResponse(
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

    private static PitchDto toPitchDto(Pitch pitch) {
        return new PitchDto(pitch.getId(), pitch.getName(), pitch.getType(), pitch.getActive());
    }

    private static OpeningHourDto toOpeningHourDto(OpeningHour oh) {
        return new OpeningHourDto(oh.getWeekday(), oh.getOpenTime(), oh.getCloseTime());
    }

    private static PriceRuleDto toPriceRuleDto(PriceRule rule) {
        return new PriceRuleDto(
            rule.getId(),
            rule.getPitchType(),
            rule.getWeekdays(),
            rule.getStartTime(),
            rule.getEndTime(),
            rule.getPricePerHour(),
            rule.getLabel()
        );
    }
}
