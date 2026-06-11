package com.monoflexia.user.infrastructure.web.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Validates that a password satisfies the minimum strength policy:
 * <ul>
 *   <li>At least 8 characters</li>
 *   <li>At least one uppercase letter (A–Z)</li>
 *   <li>At least one digit (0–9)</li>
 *   <li>At least one special character from {@code !@#$%^&*()_+-=[]{}|;':\",./<>?}</li>
 * </ul>
 */
@Documented
@Constraint(validatedBy = StrongPasswordValidator.class)
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface StrongPassword {

    String message() default
            "Password must be at least 8 characters and contain an uppercase letter, a digit, and a special character";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
