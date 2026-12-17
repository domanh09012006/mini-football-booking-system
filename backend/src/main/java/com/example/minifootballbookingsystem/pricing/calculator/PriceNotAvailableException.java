package com.example.minifootballbookingsystem.pricing.calculator;

import java.util.List;

/**
 * Thrown by {@link PriceCalculator} when part or all of a requested time window has no matching price rule.
 */
public class PriceNotAvailableException extends RuntimeException {

    private final List<TimeGap> missing;

    public PriceNotAvailableException(List<TimeGap> missing) {
        super("Chưa có bảng giá cho một số khung giờ trong lượt đặt");
        this.missing = List.copyOf(missing);
    }

    public List<TimeGap> getMissing() {
        return missing;
    }
}
