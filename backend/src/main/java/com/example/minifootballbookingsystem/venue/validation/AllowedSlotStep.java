package com.example.minifootballbookingsystem.venue.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Validates that a non-null slot step value is one of the supported values: 15, 30, or 60 minutes.
 */
@Documented
@Constraint(validatedBy = AllowedSlotStepValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface AllowedSlotStep {

    String message() default "Bước khung giờ chỉ chấp nhận 15, 30 hoặc 60 phút";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
