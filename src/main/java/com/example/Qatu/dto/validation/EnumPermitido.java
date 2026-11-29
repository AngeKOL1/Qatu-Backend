package com.example.Qatu.dto.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

// Acepta solo algunos valores de un enum
@Documented
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = EnumPermitidoValidator.class)
public @interface EnumPermitido {
    String[] value();

    String message() default "El valor no está permitido";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
