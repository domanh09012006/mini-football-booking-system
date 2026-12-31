package com.example.minifootballbookingsystem.common.exception;

import com.example.minifootballbookingsystem.booking.exception.CancelDeadlinePassedException;
import com.example.minifootballbookingsystem.pricing.calculator.PriceConfigurationException;
import com.example.minifootballbookingsystem.pricing.exception.PriceRuleOverlapException;
import com.example.minifootballbookingsystem.venue.util.VenueSlugs;
import jakarta.persistence.LockTimeoutException;
import jakarta.validation.ConstraintViolationException;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import tools.jackson.databind.exc.InvalidFormatException;

/**
 * Maps application, validation, security, and persistence exceptions to RFC 7807 {@link ProblemDetail}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final Clock clock;

    public GlobalExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().stream()
            .sorted((a, b) -> Integer.compare(validationPriority(a), validationPriority(b)))
            .forEach(error -> fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        ProblemDetail problem = buildProblem(HttpStatus.BAD_REQUEST, "Dữ liệu không hợp lệ", "Vui lòng kiểm tra lại thông tin đã nhập");
        problem.setProperty("errors", fieldErrors);
        return problem;
    }

    private static int validationPriority(FieldError error) {
        String code = error.getCode();
        if ("NotBlank".equals(code) || "NotNull".equals(code) || "NotEmpty".equals(code)) {
            return 0;
        }
        return 1;
    }

    @ExceptionHandler(FieldValidationException.class)
    public ProblemDetail handleFieldValidation(FieldValidationException ex) {
        ProblemDetail problem = buildProblem(HttpStatus.BAD_REQUEST, "Dữ liệu không hợp lệ", ex.getMessage());
        problem.setProperty("errors", ex.getFieldErrors());
        return problem;
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail handleConstraintViolation(ConstraintViolationException ex) {
        return buildProblem(HttpStatus.BAD_REQUEST, "Dữ liệu không hợp lệ", ex.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleUnreadableBody(HttpMessageNotReadableException ex) {
        Throwable cause = ex.getCause();
        if (cause instanceof InvalidFormatException invalidFormat && !invalidFormat.getPath().isEmpty()) {
            String fieldName = invalidFormat.getPath().stream()
                .map(ref -> ref.getPropertyName() != null ? ref.getPropertyName() : "[" + ref.getIndex() + "]")
                .collect(Collectors.joining("."));
            Class<?> targetType = invalidFormat.getTargetType();
            String fieldMsg;
            if (targetType != null && targetType.isEnum()) {
                String allowed = Arrays.stream(targetType.getEnumConstants())
                    .map(Object::toString)
                    .collect(Collectors.joining(", "));
                fieldMsg = "Giá trị không hợp lệ (chỉ chấp nhận: " + allowed + ")";
            } else if (targetType != null && Instant.class.isAssignableFrom(targetType)) {
                fieldMsg = "Thời điểm không đúng định dạng ISO-8601 có múi giờ";
            } else {
                fieldMsg = "Giá trị không đúng định dạng";
            }
            ProblemDetail problem = buildProblem(
                HttpStatus.BAD_REQUEST,
                "Dữ liệu không hợp lệ",
                "Vui lòng kiểm tra lại thông tin đã nhập"
            );
            problem.setProperty("errors", Map.of(fieldName, fieldMsg));
            return problem;
        }
        return buildProblem(HttpStatus.BAD_REQUEST, "Yêu cầu không hợp lệ", "Nội dung JSON không đúng định dạng");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        ProblemDetail problem = buildProblem(
            HttpStatus.BAD_REQUEST,
            "Dữ liệu không hợp lệ",
            "Tham số '" + ex.getName() + "' không đúng định dạng"
        );
        problem.setProperty("errors", Map.of(ex.getName(), "Giá trị không đúng định dạng"));
        return problem;
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ProblemDetail handleMissingParam(MissingServletRequestParameterException ex) {
        ProblemDetail problem = buildProblem(
            HttpStatus.BAD_REQUEST,
            "Dữ liệu không hợp lệ",
            "Thiếu tham số bắt buộc '" + ex.getParameterName() + "'"
        );
        problem.setProperty("errors", Map.of(ex.getParameterName(), "Tham số này không được để trống"));
        return problem;
    }

    @ExceptionHandler(BadRequestException.class)
    public ProblemDetail handleBadRequest(BadRequestException ex) {
        return buildProblem(HttpStatus.BAD_REQUEST, "Yêu cầu không hợp lệ", ex.getMessage());
    }

    @ExceptionHandler({UnauthorizedException.class, AuthenticationException.class})
    public ProblemDetail handleUnauthorized(Exception ex) {
        return buildProblem(HttpStatus.UNAUTHORIZED, "Chưa xác thực", ex.getMessage());
    }

    @ExceptionHandler({ForbiddenException.class, AccessDeniedException.class})
    public ProblemDetail handleForbidden(Exception ex) {
        return buildProblem(HttpStatus.FORBIDDEN, "Không có quyền truy cập", ex.getMessage());
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(ResourceNotFoundException ex) {
        return buildProblem(HttpStatus.NOT_FOUND, "Không tìm thấy dữ liệu", ex.getMessage());
    }

    @ExceptionHandler(PriceRuleOverlapException.class)
    public ProblemDetail handlePriceRuleOverlap(PriceRuleOverlapException ex) {
        ProblemDetail problem = buildProblem(HttpStatus.CONFLICT, "Xung đột bảng giá", ex.getMessage());
        problem.setProperty("conflict", ex.getConflict());
        return problem;
    }

    @ExceptionHandler(PriceConfigurationException.class)
    public ProblemDetail handlePriceConfiguration(PriceConfigurationException ex) {
        return buildProblem(HttpStatus.CONFLICT, "Lỗi cấu hình bảng giá", ex.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    public ProblemDetail handleConflict(ConflictException ex) {
        return buildProblem(HttpStatus.CONFLICT, "Xung đột dữ liệu", ex.getMessage());
    }

    @ExceptionHandler(CancelDeadlinePassedException.class)
    public ProblemDetail handleCancelDeadlinePassed(CancelDeadlinePassedException ex) {
        ProblemDetail problem = buildProblem(HttpStatus.CONFLICT, "Đã quá hạn hủy", ex.getMessage());
        if (ex.getVenuePhone() != null) {
            problem.setProperty("venuePhone", ex.getVenuePhone());
        }
        return problem;
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrity(DataIntegrityViolationException ex) {
        String info = extractConstraintInfo(ex).toLowerCase(Locale.ROOT);
        if (info.contains("pitches_type_check")
            || info.contains("opening_hours_check")
            || info.contains("opening_hours_weekday_check")
            || info.contains("closures_check")
            || info.contains("price_rules_check")
            || info.contains("price_rules_price_per_hour_check")
            || info.contains("price_rules_weekdays_check")
            || info.contains("bookings_price_check")
            || info.contains("bookings_status_check")
            || info.contains("bookings_source_check")
            || info.contains("bookings_check")) {
            return buildProblem(HttpStatus.BAD_REQUEST, "Dữ liệu không hợp lệ", "Dữ liệu vi phạm quy tắc ràng buộc của hệ thống");
        }
        String detail = "Dữ liệu bị trùng hoặc vi phạm ràng buộc hệ thống";
        if (info.contains("no_overlapping_bookings")) {
            detail = "Khung giờ vừa có người đặt, vui lòng chọn giờ khác";
        } else if (info.contains("bookings_cancel_token_key")) {
            detail = "Không thể tạo mã đặt sân duy nhất, vui lòng thử lại";
        } else if (info.contains("venues_slug_key")) {
            detail = VenueSlugs.TAKEN_MESSAGE;
        } else if (info.contains("users_email_key")) {
            detail = "Email đã được sử dụng";
        } else if (info.contains("pitches_venue_id_name_key")) {
            detail = "Tên sân đã tồn tại trong cụm sân này";
        } else if (info.contains("opening_hours_venue_id_weekday_key")) {
            detail = "Cấu hình giờ mở cửa bị trùng ngày trong tuần";
        }
        return buildProblem(HttpStatus.CONFLICT, "Xung đột dữ liệu", detail);
    }

    @ExceptionHandler({PessimisticLockingFailureException.class, LockTimeoutException.class})
    public ResponseEntity<ProblemDetail> handleLockFailure(Exception ex) {
        if (hasSqlState(ex, "55P03")) {
            long retryAfterSeconds = 2L;
            ProblemDetail problem = buildProblem(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Hệ thống đang bận",
                "Hệ thống đang bận, vui lòng thử lại"
            );
            problem.setProperty("retryAfterSeconds", retryAfterSeconds);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds))
                .body(problem);
        }
        String info = extractConstraintInfo(ex).toLowerCase(Locale.ROOT);
        if ((info.contains("exclusion constraint") || hasSqlState(ex, "40P01")) && info.contains("bookings")) {
            ProblemDetail problem = buildProblem(
                HttpStatus.CONFLICT,
                "Xung đột dữ liệu",
                "Khung giờ vừa có người đặt, vui lòng chọn giờ khác"
            );
            return ResponseEntity.status(HttpStatus.CONFLICT)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
        }
        log.error("Unhandled lock acquisition exception", ex);
        ProblemDetail problem = buildProblem(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "Lỗi hệ thống",
            "Đã xảy ra lỗi ngoài ý muốn, vui lòng thử lại sau"
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .body(problem);
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ProblemDetail> handleRateLimit(RateLimitExceededException ex) {
        ProblemDetail problem = buildProblem(HttpStatus.TOO_MANY_REQUESTS, "Vượt giới hạn yêu cầu", ex.getMessage());
        ResponseEntity.BodyBuilder builder = ResponseEntity
            .status(HttpStatus.TOO_MANY_REQUESTS)
            .contentType(MediaType.APPLICATION_PROBLEM_JSON);
        if (ex.getRetryAfterSeconds() != null) {
            builder.header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()));
            problem.setProperty("retryAfterSeconds", ex.getRetryAfterSeconds());
        }
        return builder.body(problem);
    }

    @ExceptionHandler(UnsupportedOperationException.class)
    public ProblemDetail handleNotImplemented(UnsupportedOperationException ex) {
        return buildProblem(HttpStatus.NOT_IMPLEMENTED, "Chức năng chưa hoàn thiện", ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex) {
        log.error("Unhandled exception", ex);
        return buildProblem(HttpStatus.INTERNAL_SERVER_ERROR, "Lỗi hệ thống", "Đã xảy ra lỗi ngoài ý muốn, vui lòng thử lại sau");
    }

    private ProblemDetail buildProblem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setProperty("timestamp", Instant.now(clock));
        return problem;
    }

    private static boolean hasSqlState(Throwable ex, String targetSqlState) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof SQLException sqlEx && targetSqlState.equals(sqlEx.getSQLState())) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private static String extractConstraintInfo(Throwable ex) {
        StringBuilder sb = new StringBuilder();
        Throwable current = ex;
        while (current != null) {
            if (current instanceof org.hibernate.exception.ConstraintViolationException hibernateEx
                && hibernateEx.getConstraintName() != null) {
                sb.append(hibernateEx.getConstraintName()).append(' ');
            }
            if (current.getMessage() != null) {
                sb.append(current.getMessage()).append(' ');
            }
            current = current.getCause();
        }
        return sb.toString();
    }
}
