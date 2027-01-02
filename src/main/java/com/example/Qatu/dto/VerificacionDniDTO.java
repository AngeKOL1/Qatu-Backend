package com.example.Qatu.dto;

import java.time.LocalDateTime;

import com.example.Qatu.models.enums.EstadoVerificacionDni;
import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class VerificacionDniDTO {
    private Integer id;
    private EstadoVerificacionDni estado;
    private String mensaje;
    private LocalDateTime venceEn;
    // Abre Perú Pass en el mismo teléfono, o se muestra como QR. Solo llega al iniciar
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String enlace;
}
