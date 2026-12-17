package com.example.minifootballbookingsystem.pitch.entity;

import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.common.time.TimeOfDayUserType;
import com.example.minifootballbookingsystem.venue.entity.Venue;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.Type;

/**
 * JPA entity mapped to the {@code opening_hours} table.
 */
@Entity
@Table(name = "opening_hours")
public class OpeningHour {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "venue_id", nullable = false)
    private Venue venue;

    @Column(nullable = false)
    private Short weekday;

    @Type(TimeOfDayUserType.class)
    @Column(name = "open_time", nullable = false)
    private TimeOfDay openTime;

    @Type(TimeOfDayUserType.class)
    @Column(name = "close_time", nullable = false)
    private TimeOfDay closeTime;

    public OpeningHour() {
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

    public Short getWeekday() {
        return weekday;
    }

    public void setWeekday(Short weekday) {
        this.weekday = weekday;
    }

    public TimeOfDay getOpenTime() {
        return openTime;
    }

    public void setOpenTime(TimeOfDay openTime) {
        this.openTime = openTime;
    }

    public TimeOfDay getCloseTime() {
        return closeTime;
    }

    public void setCloseTime(TimeOfDay closeTime) {
        this.closeTime = closeTime;
    }
}
