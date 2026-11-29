package com.example.Qatu.dto;

import com.example.Qatu.dto.validation.EnumPermitido;
import com.example.Qatu.models.enums.EstadoSugerencia;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// ResponderSugerenciaDTO.java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResponderSugerenciaDTO {

    @NotNull(message = "La acción es obligatoria")
    @EnumPermitido(value = {"ACEPTADA", "IGNORADA"},
            message = "La acción debe ser ACEPTADA o IGNORADA")
    private EstadoSugerencia accion; 
}
