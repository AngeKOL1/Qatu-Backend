package com.example.Qatu.dto.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

// Limita el tamaño en bytes UTF-8 (BCrypt solo procesa 72 bytes)
@Documented
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = MaxBytesValidator.class)
public @interface MaxBytes {
    int value();

    String message() default "El texto es demasiado largo";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
