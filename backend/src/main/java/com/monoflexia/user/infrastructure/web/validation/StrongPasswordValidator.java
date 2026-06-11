package com.monoflexia.user.infrastructure.web.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.regex.Pattern;

/**
 * Validates password strength according to {@link StrongPassword}.
 *
 * Rules:
 *  - Minimum 8 characters
 *  - At least one ASCII uppercase letter
 *  - At least one digit
 *  - At least one special character
 */
public class StrongPasswordValidator implements ConstraintValidator<StrongPassword, String> {

    private static final Pattern HAS_UPPER   = Pattern.compile("[A-Z]");
    private static final Pattern HAS_DIGIT   = Pattern.compile("[0-9]");
    private static final Pattern HAS_SPECIAL = Pattern.compile("[!@#$%^&*()_+\\-=\\[\\]{}|;':\",./<>?]");
    private static final int     MIN_LENGTH  = 8;

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) return false; // @NotBlank handles null separately

        if (value.length() < MIN_LENGTH)        return fail(context, "Password must be at least 8 characters");
        if (!HAS_UPPER.matcher(value).find())   return fail(context, "Password must contain at least one uppercase letter");
        if (!HAS_DIGIT.matcher(value).find())   return fail(context, "Password must contain at least one digit");
        if (!HAS_SPECIAL.matcher(value).find()) return fail(context, "Password must contain at least one special character (!@#$%...)");

        return true;
    }

    private boolean fail(ConstraintValidatorContext context, String message) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message).addConstraintViolation();
        return false;
    }
}
