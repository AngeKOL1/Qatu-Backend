package com.example.Qatu.dto.validation;

import java.util.List;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class CoordenadasPoligonoValidator
        implements ConstraintValidator<CoordenadasPoligono, List<List<Double>>> {

    private static final int MIN_PUNTOS = 4;

    @Override
    public boolean isValid(List<List<Double>> puntos, ConstraintValidatorContext context) {
        if (puntos == null) {
            return true; // lo cubre @NotNull
        }
        if (puntos.size() < MIN_PUNTOS || !puntos.stream().allMatch(this::esPuntoValido)) {
            return false;
        }
        // Cerrado: el último punto debe repetir el primero
        List<Double> primero = puntos.get(0);
        List<Double> ultimo = puntos.get(puntos.size() - 1);
        return primero.get(0).doubleValue() == ultimo.get(0).doubleValue()
                && primero.get(1).doubleValue() == ultimo.get(1).doubleValue();
    }

    // Cada punto es [lng, lat]
    private boolean esPuntoValido(List<Double> punto) {
        return punto != null
                && punto.size() == 2
                && estaEnRango(punto.get(0), 180)
                && estaEnRango(punto.get(1), 90);
    }

    // NaN e infinito no cumplen la comparación
    private boolean estaEnRango(Double valor, double limite) {
        return valor != null && Math.abs(valor) <= limite;
    }
}
