package com.example.Qatu.dto.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

// Limita enteros y decimales; a diferencia de @Digits, rechaza NaN e infinito sin fallar
@Documented
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = DecimalesPermitidosValidator.class)
public @interface DecimalesPermitidos {
    int enteros();

    int decimales();

    String message() default "El número tiene demasiados dígitos";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
