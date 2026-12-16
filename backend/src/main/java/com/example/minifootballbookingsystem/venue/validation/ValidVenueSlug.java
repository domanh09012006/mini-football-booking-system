package com.example.minifootballbookingsystem.venue.validation;

import com.example.minifootballbookingsystem.venue.util.VenueSlugs;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Validates that a non-blank venue slug is not reserved and matches format/length rules in {@link VenueSlugs}.
 */
@Documented
@Constraint(validatedBy = ValidVenueSlugValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidVenueSlug {

    String message() default VenueSlugs.INVALID_FORMAT_MESSAGE;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
