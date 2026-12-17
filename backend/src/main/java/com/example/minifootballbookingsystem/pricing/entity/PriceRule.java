package com.example.minifootballbookingsystem.pricing.entity;

import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.common.time.TimeOfDayUserType;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import com.example.minifootballbookingsystem.venue.entity.Venue;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Type;
import org.hibernate.type.SqlTypes;

/**
 * JPA entity mapped to the {@code price_rules} table.
 */
@Entity
@Table(name = "price_rules")
public class PriceRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "venue_id", nullable = false)
    private Venue venue;

    @Enumerated(EnumType.STRING)
    @Column(name = "pitch_type", nullable = false, length = 10)
    private PitchType pitchType;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "weekdays", columnDefinition = "smallint[]", nullable = false)
    private List<Short> weekdays;

    @Type(TimeOfDayUserType.class)
    @Column(name = "start_time", nullable = false)
    private TimeOfDay startTime;

    @Type(TimeOfDayUserType.class)
    @Column(name = "end_time", nullable = false)
    private TimeOfDay endTime;

    @Column(name = "price_per_hour", nullable = false)
    private Integer pricePerHour;

    @Column(length = 40)
    private String label;

    public PriceRule() {
    }

    public Long getId() {
        return id;
    }

    public Venue getVenue() {
        return venue;
    }

    public void setVenue(Venue venue) {
        this.venue = venue;
    }

    public PitchType getPitchType() {
        return pitchType;
    }

    public void setPitchType(PitchType pitchType) {
        this.pitchType = pitchType;
    }

    public List<Short> getWeekdays() {
        return weekdays;
    }

    public void setWeekdays(List<Short> weekdays) {
        this.weekdays = weekdays;
    }

    public TimeOfDay getStartTime() {
        return startTime;
    }

    public void setStartTime(TimeOfDay startTime) {
        this.startTime = startTime;
    }

    public TimeOfDay getEndTime() {
        return endTime;
    }

    public void setEndTime(TimeOfDay endTime) {
        this.endTime = endTime;
    }

    public Integer getPricePerHour() {
        return pricePerHour;
    }

    public void setPricePerHour(Integer pricePerHour) {
        this.pricePerHour = pricePerHour;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }
}
