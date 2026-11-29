package com.example.Qatu.dto.validation;

import com.example.Qatu.dto.VendedorRegisterDTO;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class HorarioValidoValidator
        implements ConstraintValidator<HorarioValido, VendedorRegisterDTO> {

    @Override
    public boolean isValid(VendedorRegisterDTO dto, ConstraintValidatorContext context) {
        if (dto == null || dto.getHorarioInicio() == null || dto.getHorarioFin() == null
                || !dto.getHorarioInicio().equals(dto.getHorarioFin())) {
            return true;
        }
        // El error se informa en el campo horarioFin
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("horarioFin")
                .addConstraintViolation();
        return false;
    }
}
