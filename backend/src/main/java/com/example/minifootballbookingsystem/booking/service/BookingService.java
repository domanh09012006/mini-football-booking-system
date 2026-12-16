package com.example.minifootballbookingsystem.booking.service;

import com.example.minifootballbookingsystem.booking.dto.CreatePublicBookingRequest;
import com.example.minifootballbookingsystem.booking.dto.CreatePublicBookingResponse;
import com.example.minifootballbookingsystem.booking.dto.OwnerBookingResponse;
import com.example.minifootballbookingsystem.booking.entity.Booking;
import com.example.minifootballbookingsystem.booking.repository.BookingRepository;
import com.example.minifootballbookingsystem.venue.entity.Venue;
import com.example.minifootballbookingsystem.venue.service.VenueAccessService;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles owner booking queries and public booking creation.
 */
@Service
public class BookingService {

    private final VenueAccessService venueAccessService;
    private final BookingRepository bookingRepository;

    public BookingService(VenueAccessService venueAccessService, BookingRepository bookingRepository) {
        this.venueAccessService = venueAccessService;
        this.bookingRepository = bookingRepository;
    }

    /**
     * Returns all bookings overlapping the given local calendar date for an owned venue.
     */
    @Transactional(readOnly = true)
    public List<OwnerBookingResponse> getOwnerBookingsForDate(Long venueId, Long ownerId, LocalDate date) {
        Venue venue = venueAccessService.requireOwnedVenue(venueId, ownerId);
        ZoneId zoneId = ZoneId.of(venue.getTimezone());
        Instant dayStart = date.atStartOfDay(zoneId).toInstant();
        Instant dayEnd = date.plusDays(1).atStartOfDay(zoneId).toInstant();

        return bookingRepository.findOverlappingInDay(venue.getId(), dayStart, dayEnd)
            .stream()
            .map(BookingService::toOwnerBookingResponse)
            .toList();
    }

    /**
     * Tạo lượt đặt sân công khai cho khách vãng lai.
     *
     * <p>Luồng chính theo THIET_KE.md mục 5:
     * <ol>
     *   <li>Tìm venue theo {@code slug}; kiểm tra sân thuộc venue và đang ở trạng thái {@code active = true}.</li>
     *   <li>Kiểm tra khung giờ nằm trong giờ mở cửa của ngày đó, không giao với khoảng đóng sân ({@code closures}), thỏa thời gian báo trước tối thiểu ({@code min_notice_min}) và đặt trước tối đa ({@code max_advance_days}), đồng thời thời lượng hợp lệ (bội số của {@code slot_step_min}).</li>
     *   <li>Kiểm tra giới hạn số lượt đặt đang chờ của số điện thoại ({@code max_pending_per_phone}).</li>
     *   <li>Gọi {@code PriceCalculator} tính giá, tách từng đoạn thời gian theo {@code price_rules}.</li>
     *   <li>Thực hiện {@code INSERT} booking trong transaction; nếu vi phạm constraint {@code no_overlapping_bookings} thì trả HTTP 409 ("Khung giờ vừa có người đặt, vui lòng chọn giờ khác").</li>
     *   <li>Sinh {@code cancel_token} ngẫu nhiên duy nhất và trả tóm tắt lượt đặt cho khách.</li>
     * </ol>
     *
     * @param slug mã định danh cụm sân trên URL
     * @param request thông tin đặt sân của khách
     * @return tóm tắt lượt đặt kèm {@code cancel_token}
     * @throws UnsupportedOperationException chức năng chưa cài đặt ở giai đoạn nền tảng
     */
    @Transactional
    public CreatePublicBookingResponse createPublicBooking(String slug, CreatePublicBookingRequest request) {
        throw new UnsupportedOperationException(
            "TODO: Chưa cài đặt logic tạo booking công khai (THIET_KE.md mục 5)"
        );
    }

    private static OwnerBookingResponse toOwnerBookingResponse(Booking booking) {
        return new OwnerBookingResponse(
            booking.getId(),
            booking.getVenue().getId(),
            booking.getPitch().getId(),
            booking.getPitch().getName(),
            booking.getPitch().getType(),
            booking.getCustomerName(),
            booking.getPhone(),
            booking.getTeamName(),
            booking.getStartAt(),
            booking.getEndAt(),
            booking.getPrice(),
            booking.getStatus(),
            booking.getSource(),
            booking.getSeenByOwner(),
            booking.getCreatedAt()
        );
    }
}
