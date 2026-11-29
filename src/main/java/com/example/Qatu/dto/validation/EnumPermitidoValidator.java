package com.example.Qatu.dto.validation;

import java.util.Set;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class EnumPermitidoValidator implements ConstraintValidator<EnumPermitido, Enum<?>> {

    private Set<String> permitidos;

    @Override
    public void initialize(EnumPermitido anotacion) {
        this.permitidos = Set.of(anotacion.value());
    }

    @Override
    public boolean isValid(Enum<?> valor, ConstraintValidatorContext context) {
        return valor == null || permitidos.contains(valor.name());
    }
}
