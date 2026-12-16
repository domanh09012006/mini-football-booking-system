package com.example.minifootballbookingsystem.common.exception;

import com.example.minifootballbookingsystem.venue.util.VenueSlugs;
import jakarta.validation.ConstraintViolationException;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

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

    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail handleConstraintViolation(ConstraintViolationException ex) {
        return buildProblem(HttpStatus.BAD_REQUEST, "Dữ liệu không hợp lệ", ex.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleUnreadableBody(HttpMessageNotReadableException ex) {
        return buildProblem(HttpStatus.BAD_REQUEST, "Yêu cầu không hợp lệ", "Nội dung JSON không đúng định dạng");
    }

    @ExceptionHandler({
        BadRequestException.class,
        MethodArgumentTypeMismatchException.class,
        MissingServletRequestParameterException.class
    })
    public ProblemDetail handleBadRequest(Exception ex) {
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

    @ExceptionHandler(ConflictException.class)
    public ProblemDetail handleConflict(ConflictException ex) {
        return buildProblem(HttpStatus.CONFLICT, "Xung đột dữ liệu", ex.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrity(DataIntegrityViolationException ex) {
        String info = extractConstraintInfo(ex).toLowerCase(Locale.ROOT);
        String detail = "Dữ liệu bị trùng hoặc vi phạm ràng buộc hệ thống";
        if (info.contains("no_overlapping_bookings")) {
            detail = "Khung giờ vừa có người đặt, vui lòng chọn giờ khác";
        } else if (info.contains("venues_slug_key")) {
            detail = VenueSlugs.TAKEN_MESSAGE;
        } else if (info.contains("users_email_key")) {
            detail = "Email đã được sử dụng";
        }
        return buildProblem(HttpStatus.CONFLICT, "Xung đột dữ liệu", detail);
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ProblemDetail handleRateLimit(RateLimitExceededException ex) {
        return buildProblem(HttpStatus.TOO_MANY_REQUESTS, "Vượt giới hạn yêu cầu", ex.getMessage());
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
