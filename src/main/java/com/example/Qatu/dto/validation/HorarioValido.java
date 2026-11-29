package com.example.Qatu.dto.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

// Permite horarios que cruzan la medianoche (18:00 a 02:00); solo rechaza horas iguales
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = HorarioValidoValidator.class)
public @interface HorarioValido {
    String message() default "El horario de fin debe ser distinto al horario de inicio";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
