package com.example.Qatu.dto.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

// Valida la forma de las coordenadas; los cruces de lados se validan en el servicio
@Documented
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = CoordenadasPoligonoValidator.class)
public @interface CoordenadasPoligono {
    String message() default "El polígono debe tener al menos 4 puntos [lng, lat] válidos y estar cerrado";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
