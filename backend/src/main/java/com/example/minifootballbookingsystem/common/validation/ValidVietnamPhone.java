package com.example.minifootballbookingsystem.common.validation;

import com.example.minifootballbookingsystem.common.util.PhoneNumbers;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Validates that a non-blank phone string normalizes to a valid Vietnamese 10-digit number
 * ({@code ^0[0-9]{9}$}) using {@link PhoneNumbers}.
 */
@Documented
@Constraint(validatedBy = ValidVietnamPhoneValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidVietnamPhone {

    String message() default PhoneNumbers.INVALID_MESSAGE;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
