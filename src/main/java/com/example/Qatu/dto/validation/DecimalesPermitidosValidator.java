package com.example.Qatu.dto.validation;

import java.math.BigDecimal;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class DecimalesPermitidosValidator
        implements ConstraintValidator<DecimalesPermitidos, Double> {

    private int enteros;
    private int decimales;

    @Override
    public void initialize(DecimalesPermitidos anotacion) {
        this.enteros = anotacion.enteros();
        this.decimales = anotacion.decimales();
    }

    @Override
    public boolean isValid(Double valor, ConstraintValidatorContext context) {
        if (valor == null) {
            return true;
        }
        if (!Double.isFinite(valor)) {
            return false;
        }
        BigDecimal numero = BigDecimal.valueOf(valor).stripTrailingZeros();
        return numero.scale() <= decimales
                && numero.precision() - numero.scale() <= enteros;
    }
}
