package com.example.minifootballbookingsystem.pricing.repository;

import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import com.example.minifootballbookingsystem.pricing.entity.PriceRule;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository for {@link PriceRule} entities.
 */
public interface PriceRuleRepository extends JpaRepository<PriceRule, Long> {

    List<PriceRule> findByVenueId(Long venueId);

    List<PriceRule> findByVenueIdAndPitchType(Long venueId, PitchType pitchType);

    List<PriceRule> findByVenueIdOrderByPitchTypeAscStartTimeAsc(Long venueId);

    Optional<PriceRule> findByIdAndVenueId(Long id, Long venueId);

    long countByVenueId(Long venueId);
}
