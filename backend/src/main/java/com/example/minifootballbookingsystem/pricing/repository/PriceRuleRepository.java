package com.example.minifootballbookingsystem.pricing.repository;

import com.example.minifootballbookingsystem.pricing.entity.PriceRule;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository for {@link PriceRule} entities.
 */
public interface PriceRuleRepository extends JpaRepository<PriceRule, Long> {

    List<PriceRule> findByVenueIdOrderByPitchTypeAscStartTimeAsc(Long venueId);
}
