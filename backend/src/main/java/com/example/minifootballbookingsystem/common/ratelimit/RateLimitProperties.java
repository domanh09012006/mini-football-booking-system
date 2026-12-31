package com.example.minifootballbookingsystem.common.ratelimit;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Rate-limit configuration bound from {@code app.rate-limit}.
 */
@ConfigurationProperties(prefix = "app.rate-limit")
public class RateLimitProperties {

    private boolean enabled = true;
    private int maxKeys = RateLimiter.DEFAULT_MAX_KEYS;
    private List<String> trustedProxies = new ArrayList<>(List.of(
        "127.0.0.1",
        "::1",
        "10.0.0.0/8",
        "172.16.0.0/12",
        "192.168.0.0/16"
    ));
    private int loginPerIpEmailPer15Min = 5;
    private int loginPerIpPer15Min = 20;
    private int registerPerIpPerHour = 5;
    private int bookingPerIpPerHour = 20;
    private int availabilityPerIpPerMin = 120;
    private int bookingTokenPerIpPerMin = 30;
    private int aiPerIpPerDay = 30;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getMaxKeys() {
        return maxKeys;
    }

    public void setMaxKeys(int maxKeys) {
        this.maxKeys = maxKeys;
    }

    public List<String> getTrustedProxies() {
        return trustedProxies;
    }

    public void setTrustedProxies(List<String> trustedProxies) {
        this.trustedProxies = trustedProxies == null ? new ArrayList<>() : new ArrayList<>(trustedProxies);
    }

    public int getLoginPerIpEmailPer15Min() {
        return loginPerIpEmailPer15Min;
    }

    public void setLoginPerIpEmailPer15Min(int loginPerIpEmailPer15Min) {
        this.loginPerIpEmailPer15Min = loginPerIpEmailPer15Min;
    }

    public int getLoginPerIpPer15Min() {
        return loginPerIpPer15Min;
    }

    public void setLoginPerIpPer15Min(int loginPerIpPer15Min) {
        this.loginPerIpPer15Min = loginPerIpPer15Min;
    }

    public int getRegisterPerIpPerHour() {
        return registerPerIpPerHour;
    }

    public void setRegisterPerIpPerHour(int registerPerIpPerHour) {
        this.registerPerIpPerHour = registerPerIpPerHour;
    }

    public int getBookingPerIpPerHour() {
        return bookingPerIpPerHour;
    }

    public void setBookingPerIpPerHour(int bookingPerIpPerHour) {
        this.bookingPerIpPerHour = bookingPerIpPerHour;
    }

    public int getAvailabilityPerIpPerMin() {
        return availabilityPerIpPerMin;
    }

    public void setAvailabilityPerIpPerMin(int availabilityPerIpPerMin) {
        this.availabilityPerIpPerMin = availabilityPerIpPerMin;
    }

    public int getBookingTokenPerIpPerMin() {
        return bookingTokenPerIpPerMin;
    }

    public void setBookingTokenPerIpPerMin(int bookingTokenPerIpPerMin) {
        this.bookingTokenPerIpPerMin = bookingTokenPerIpPerMin;
    }

    public int getAiPerIpPerDay() {
        return aiPerIpPerDay;
    }

    public void setAiPerIpPerDay(int aiPerIpPerDay) {
        this.aiPerIpPerDay = aiPerIpPerDay;
    }
}
