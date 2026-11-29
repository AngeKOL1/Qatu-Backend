package com.example.Qatu.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ActualizarReporteDTO {
    @NotBlank(message = "El estado del reporte no puede estar vacío")
    @Pattern(regexp = "ABIERTO|EN_REVISION|CERRADO",
            message = "El estado debe ser ABIERTO, EN_REVISION o CERRADO")
    private String estado;
    @Size(max = 500, message = "La respuesta no puede superar los 500 caracteres")
    private String respuesta;
}
