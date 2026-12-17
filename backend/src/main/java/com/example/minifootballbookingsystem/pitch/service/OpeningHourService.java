package com.example.minifootballbookingsystem.pitch.service;

import com.example.minifootballbookingsystem.common.exception.FieldValidationException;
import com.example.minifootballbookingsystem.common.exception.ResourceNotFoundException;
import com.example.minifootballbookingsystem.common.time.TimeOfDay;
import com.example.minifootballbookingsystem.pitch.dto.OwnerOpeningHourItem;
import com.example.minifootballbookingsystem.pitch.dto.UpdateOpeningHourItem;
import com.example.minifootballbookingsystem.pitch.entity.OpeningHour;
import com.example.minifootballbookingsystem.pitch.repository.OpeningHourRepository;
import com.example.minifootballbookingsystem.venue.entity.Venue;
import com.example.minifootballbookingsystem.venue.repository.VenueRepository;
import com.example.minifootballbookingsystem.venue.service.VenueAccessService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Owner opening hours management (full 7-day read and atomic weekly replacement).
 */
@Service
@Transactional(readOnly = true)
public class OpeningHourService {

    private final VenueAccessService venueAccessService;
    private final VenueRepository venueRepository;
    private final OpeningHourRepository openingHourRepository;

    public OpeningHourService(
        VenueAccessService venueAccessService,
        VenueRepository venueRepository,
        OpeningHourRepository openingHourRepository
    ) {
        this.venueAccessService = venueAccessService;
        this.venueRepository = venueRepository;
        this.openingHourRepository = openingHourRepository;
    }

    public List<OwnerOpeningHourItem> getOpeningHours(Long venueId, Long ownerId) {
        venueAccessService.requireOwnedVenue(venueId, ownerId);

        Map<Integer, OpeningHour> byWeekday = new HashMap<>();
        for (OpeningHour oh : openingHourRepository.findByVenueIdOrderByWeekdayAsc(venueId)) {
            byWeekday.put(oh.getWeekday().intValue(), oh);
        }

        List<OwnerOpeningHourItem> result = new ArrayList<>(7);
        for (int weekday = 1; weekday <= 7; weekday++) {
            OpeningHour existing = byWeekday.get(weekday);
            if (existing == null) {
                result.add(new OwnerOpeningHourItem(weekday, true, null, null));
            } else {
                result.add(new OwnerOpeningHourItem(weekday, false, existing.getOpenTime(), existing.getCloseTime()));
            }
        }
        return result;
    }

    @Transactional
    public List<OwnerOpeningHourItem> replaceOpeningHours(
        Long venueId,
        Long ownerId,
        List<UpdateOpeningHourItem> items
    ) {
        Venue venue = venueAccessService.requireOwnedVenue(venueId, ownerId);
        int slotStepMin = venue.getSlotStepMin();

        Map<String, String> errors = new LinkedHashMap<>();
        if (items == null || items.isEmpty()) {
            errors.put("openingHours", "Phải cung cấp đầy đủ 7 ngày trong tuần (từ Thứ Hai đến Chủ nhật)");
            throw new FieldValidationException(errors);
        }

        Set<Integer> seenWeekdays = new HashSet<>();
        Map<Integer, OwnerOpeningHourItem> parsedByWeekday = new TreeMap<>();

        for (int i = 0; i < items.size(); i++) {
            UpdateOpeningHourItem item = items.get(i);
            if (item == null) {
                errors.put("days[" + i + "]", "Thông tin ngày không được để trống");
                continue;
            }
            Integer weekday = item.weekday();
            if (weekday == null || weekday < 1 || weekday > 7) {
                errors.put("days[" + i + "].weekday", "Thứ trong tuần phải từ 1 (Thứ Hai) đến 7 (Chủ nhật)");
                continue;
            }

            String dayKey = "weekday." + weekday;
            String label = weekdayLabel(weekday);

            if (!seenWeekdays.add(weekday)) {
                errors.put(dayKey, label + " bị trùng lặp");
                continue;
            }

            boolean closed = Boolean.TRUE.equals(item.closed());
            if (closed) {
                parsedByWeekday.put(weekday, new OwnerOpeningHourItem(weekday, true, null, null));
                continue;
            }

            TimeOfDay open = null;
            TimeOfDay close = null;

            if (item.openTime() == null || item.openTime().isBlank()) {
                errors.put(dayKey + ".openTime", label + ": giờ mở cửa không được để trống");
            } else {
                Optional<TimeOfDay> parsedOpen = TimeOfDay.tryParse(item.openTime());
                if (parsedOpen.isEmpty() || parsedOpen.get().isEndOfDay()) {
                    errors.put(
                        dayKey + ".openTime",
                        label + ": giờ mở cửa không hợp lệ (định dạng HH:mm, từ 00:00 đến 23:59)"
                    );
                } else if (!parsedOpen.get().isMultipleOf(slotStepMin)) {
                    errors.put(
                        dayKey + ".openTime",
                        label + ": giờ mở cửa phải là bội số của bước khung giờ (" + slotStepMin + " phút)"
                    );
                } else {
                    open = parsedOpen.get();
                }
            }

            if (item.closeTime() == null || item.closeTime().isBlank()) {
                errors.put(dayKey + ".closeTime", label + ": giờ đóng cửa không được để trống");
            } else {
                Optional<TimeOfDay> parsedClose = TimeOfDay.tryParse(item.closeTime());
                if (parsedClose.isEmpty()) {
                    errors.put(
                        dayKey + ".closeTime",
                        label + ": giờ đóng cửa không hợp lệ (định dạng HH:mm, tối đa 24:00)"
                    );
                } else if (!parsedClose.get().isMultipleOf(slotStepMin)) {
                    errors.put(
                        dayKey + ".closeTime",
                        label + ": giờ đóng cửa phải là bội số của bước khung giờ (" + slotStepMin + " phút)"
                    );
                } else {
                    close = parsedClose.get();
                }
            }

            if (open != null && close != null && !open.isBefore(close)) {
                errors.put(dayKey + ".closeTime", label + ": giờ đóng cửa phải sau giờ mở cửa");
            } else if (open != null && close != null) {
                parsedByWeekday.put(weekday, new OwnerOpeningHourItem(weekday, false, open, close));
            }
        }

        for (int weekday = 1; weekday <= 7; weekday++) {
            if (!seenWeekdays.contains(weekday)) {
                errors.put("weekday." + weekday, "Thiếu cấu hình cho " + weekdayLabel(weekday));
            }
        }

        if (items.size() != 7 && errors.isEmpty()) {
            errors.put("openingHours", "Phải cung cấp đúng 7 ngày trong tuần (từ Thứ Hai đến Chủ nhật)");
        }

        if (!errors.isEmpty()) {
            throw new FieldValidationException(errors);
        }

        Venue lockedVenue = venueRepository.findByIdForUpdate(venueId)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cụm sân ID=" + venueId));

        openingHourRepository.deleteByVenueId(venueId);
        openingHourRepository.flush();

        List<OpeningHour> toSave = new ArrayList<>();
        for (int weekday = 1; weekday <= 7; weekday++) {
            OwnerOpeningHourItem day = parsedByWeekday.get(weekday);
            if (day != null && !day.closed()) {
                OpeningHour entity = new OpeningHour();
                entity.setVenue(lockedVenue);
                entity.setWeekday((short) weekday);
                entity.setOpenTime(day.openTime());
                entity.setCloseTime(day.closeTime());
                toSave.add(entity);
            }
        }
        openingHourRepository.saveAllAndFlush(toSave);

        return new ArrayList<>(parsedByWeekday.values());
    }

    private static String weekdayLabel(int weekday) {
        return switch (weekday) {
            case 1 -> "Thứ Hai";
            case 2 -> "Thứ Ba";
            case 3 -> "Thứ Tư";
            case 4 -> "Thứ Năm";
            case 5 -> "Thứ Sáu";
            case 6 -> "Thứ Bảy";
            case 7 -> "Chủ nhật";
            default -> "Thứ " + weekday;
        };
    }
}
