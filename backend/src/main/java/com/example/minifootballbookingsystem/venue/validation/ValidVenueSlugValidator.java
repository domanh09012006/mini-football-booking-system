package com.example.minifootballbookingsystem.venue.validation;

import com.example.minifootballbookingsystem.venue.util.VenueSlugs;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Bean Validation validator for {@link ValidVenueSlug}.
 */
public class ValidVenueSlugValidator implements ConstraintValidator<ValidVenueSlug, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) {
            return true;
        }
        String normalized = VenueSlugs.normalize(value);
        if (VenueSlugs.isReserved(normalized)) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(VenueSlugs.RESERVED_MESSAGE)
                .addConstraintViolation();
            return false;
        }
        if (!VenueSlugs.isValidFormat(normalized)) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(VenueSlugs.INVALID_FORMAT_MESSAGE)
                .addConstraintViolation();
            return false;
        }
        return true;
    }
}
