package com.example.minifootballbookingsystem.pricing.calculator;

import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Pure domain specification of a pricing rule (decoupled from JPA entities and Spring).
 */
public record PriceRuleSpec(
    Long id,
    PitchType pitchType,
    Set<Integer> weekdays,
    TimeOfDay startTime,
    TimeOfDay endTime,
    int pricePerHour,
    String label
) {
    public PriceRuleSpec {
        Objects.requireNonNull(pitchType, "pitchType không được null");
        Objects.requireNonNull(weekdays, "weekdays không được null");
        Objects.requireNonNull(startTime, "startTime không được null");
        Objects.requireNonNull(endTime, "endTime không được null");
        if (weekdays.isEmpty()) {
            throw new IllegalArgumentException("weekdays không được rỗng");
        }
        Set<Integer> sorted = new TreeSet<>();
        for (Integer day : weekdays) {
            if (day == null || day < 1 || day > 7) {
                throw new IllegalArgumentException("Thứ trong tuần phải từ 1 đến 7: " + day);
            }
            sorted.add(day);
        }
        weekdays = Collections.unmodifiableSet(sorted);
        if (!startTime.isBefore(endTime)) {
            throw new IllegalArgumentException("startTime phải trước endTime");
        }
        if (pricePerHour < 0) {
            throw new IllegalArgumentException("pricePerHour phải >= 0");
        }
    }

    public boolean appliesTo(PitchType targetType, int weekday) {
        return this.pitchType == targetType && this.weekdays.contains(weekday);
    }

    public boolean overlapsWith(PriceRuleSpec other) {
        if (this.pitchType != other.pitchType) {
            return false;
        }
        boolean sharesWeekday = false;
        for (Integer day : this.weekdays) {
            if (other.weekdays.contains(day)) {
                sharesWeekday = true;
                break;
            }
        }
        return sharesWeekday
            && this.startTime.isBefore(other.endTime)
            && other.startTime.isBefore(this.endTime);
    }
}
