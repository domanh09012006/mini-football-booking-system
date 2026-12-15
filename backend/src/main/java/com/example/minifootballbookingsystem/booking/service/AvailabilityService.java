package com.example.minifootballbookingsystem.booking.service;

import com.example.minifootballbookingsystem.booking.dto.AvailabilityResponse;
import com.example.minifootballbookingsystem.pitch.entity.PitchType;
import java.time.LocalDate;
import org.springframework.stereotype.Service;

/**
 * Computes available booking slots and prices for a venue on a given date.
 */
@Service
public class AvailabilityService {

    /**
     * Tính danh sách khung giờ trống kèm giá cho từng sân hợp lệ của cụm sân trong ngày được chọn.
     *
     * <p>Quy trình thiết kế (THIET_KE.md mục 5):
     * <ol>
     *   <li>Tìm cụm sân theo {@code slug} và lấy danh sách sân {@code active = true} (lọc theo {@code pitchType} nếu có).</li>
     *   <li>Lấy giờ mở cửa trong ngày theo thứ trong tuần tại múi giờ của cụm sân.</li>
     *   <li>Thu thập các khoảng bận của từng sân gồm booking không ở trạng thái {@code CANCELLED} và các khoảng đóng sân ({@code closures}).</li>
     *   <li>Dùng hàm thuần {@code SlotCalculator} với bước {@code slot_step_min}, thời lượng {@code durationMin}, và mốc đặt trước tối thiểu {@code min_notice_min}.</li>
     *   <li>Dùng hàm thuần {@code PriceCalculator} tính giá cho từng khung giờ trống theo từng đoạn rơi vào {@code price_rules}.</li>
     * </ol>
     *
     * @param slug mã định danh cụm sân trên URL
     * @param date ngày cần tra cứu theo múi giờ cụm sân
     * @param durationMin thời lượng đá (phút), phải là bội của {@code slot_step_min}
     * @param pitchType loại sân cần lọc (có thể null để lấy tất cả)
     * @return danh sách khung giờ trống kèm giá theo từng sân
     * @throws UnsupportedOperationException chức năng chưa cài đặt ở giai đoạn nền tảng
     */
    public AvailabilityResponse getAvailability(
        String slug,
        LocalDate date,
        Integer durationMin,
        PitchType pitchType
    ) {
        throw new UnsupportedOperationException(
            "TODO: Chưa cài đặt SlotCalculator và PriceCalculator cho endpoint availability"
        );
    }
}
