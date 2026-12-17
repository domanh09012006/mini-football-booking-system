package com.example.minifootballbookingsystem.common.exception;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Thrown when request validation fails at the service layer and requires per-field error reporting
 * in RFC 7807 {@code ProblemDetail} (HTTP 400).
 */
public class FieldValidationException extends RuntimeException {

    private final Map<String, String> fieldErrors;

    public FieldValidationException(Map<String, String> fieldErrors) {
        this("Vui lòng kiểm tra lại thông tin đã nhập", fieldErrors);
    }

    public FieldValidationException(String detail, Map<String, String> fieldErrors) {
        super(detail);
        this.fieldErrors = Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors));
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
