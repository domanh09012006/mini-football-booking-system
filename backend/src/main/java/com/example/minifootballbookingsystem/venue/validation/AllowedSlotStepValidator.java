package com.example.minifootballbookingsystem.venue.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.Set;

/**
 * Bean Validation validator for {@link AllowedSlotStep}.
 */
public class AllowedSlotStepValidator implements ConstraintValidator<AllowedSlotStep, Integer> {

    private static final Set<Integer> ALLOWED_STEPS = Set.of(15, 30, 60);

    @Override
    public boolean isValid(Integer value, ConstraintValidatorContext context) {
        return value == null || ALLOWED_STEPS.contains(value);
    }
}
