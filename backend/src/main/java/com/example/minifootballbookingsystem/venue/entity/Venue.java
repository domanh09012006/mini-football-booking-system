package com.example.minifootballbookingsystem.venue.entity;

import com.example.minifootballbookingsystem.auth.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * JPA entity mapped to the {@code venues} table.
 */
@Entity
@Table(name = "venues")
public class Venue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, unique = true, length = 60)
    private String slug;

    @Column(length = 255)
    private String address;

    @Column(length = 20)
    private String phone;

    @Column(nullable = false, length = 50)
    private String timezone = "Asia/Ho_Chi_Minh";

    @Column(name = "slot_step_min", nullable = false)
    private Integer slotStepMin = 30;

    @Column(name = "min_notice_min", nullable = false)
    private Integer minNoticeMin = 60;

    @Column(name = "max_advance_days", nullable = false)
    private Integer maxAdvanceDays = 30;

    @Column(name = "cancel_before_hours", nullable = false)
    private Integer cancelBeforeHours = 24;

    @Column(name = "max_pending_per_phone", nullable = false)
    private Integer maxPendingPerPhone = 3;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public Venue() {
    }

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public User getOwner() {
        return owner;
    }

    public void setOwner(User owner) {
        this.owner = owner;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSlug() {
        return slug;
    }

    public void setSlug(String slug) {
        this.slug = slug;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getTimezone() {
        return timezone;
    }

    public void setTimezone(String timezone) {
        this.timezone = timezone;
    }

    public Integer getSlotStepMin() {
        return slotStepMin;
    }

    public void setSlotStepMin(Integer slotStepMin) {
        this.slotStepMin = slotStepMin;
    }

    public Integer getMinNoticeMin() {
        return minNoticeMin;
    }

    public void setMinNoticeMin(Integer minNoticeMin) {
        this.minNoticeMin = minNoticeMin;
    }

    public Integer getMaxAdvanceDays() {
        return maxAdvanceDays;
    }

    public void setMaxAdvanceDays(Integer maxAdvanceDays) {
        this.maxAdvanceDays = maxAdvanceDays;
    }

    public Integer getCancelBeforeHours() {
        return cancelBeforeHours;
    }

    public void setCancelBeforeHours(Integer cancelBeforeHours) {
        this.cancelBeforeHours = cancelBeforeHours;
    }

    public Integer getMaxPendingPerPhone() {
        return maxPendingPerPhone;
    }

    public void setMaxPendingPerPhone(Integer maxPendingPerPhone) {
        this.maxPendingPerPhone = maxPendingPerPhone;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
