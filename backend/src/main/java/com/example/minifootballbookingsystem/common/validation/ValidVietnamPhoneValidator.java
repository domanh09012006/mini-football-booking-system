package com.example.minifootballbookingsystem.common.validation;

import com.example.minifootballbookingsystem.common.util.PhoneNumbers;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Bean Validation validator delegating to {@link PhoneNumbers#isValid(String)}.
 */
public class ValidVietnamPhoneValidator implements ConstraintValidator<ValidVietnamPhone, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) {
            return true;
        }
        return PhoneNumbers.isValid(value);
    }
}
