package com.example.Qatu.dto;

import com.example.Qatu.models.enums.RolCuenta;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GenerarCodigoDTO {

    @NotNull(message = "El rol es obligatorio")
    private RolCuenta rol;

    @NotNull(message = "El id de la cuenta es obligatorio")
    private Integer id;
}
