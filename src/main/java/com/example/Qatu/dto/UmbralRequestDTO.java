package com.example.Qatu.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// Los límites son los mismos que los de los controles del panel web
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UmbralRequestDTO {

    @NotNull(message = "El umbral rojo es obligatorio")
    @Min(value = 2, message = "El umbral rojo debe ser al menos 2")
    @Max(value = 50, message = "El umbral rojo no puede superar 50")
    private Integer umbralRojo;

    @NotNull(message = "El umbral amarillo es obligatorio")
    @Min(value = 1, message = "El umbral amarillo debe ser al menos 1")
    @Max(value = 49, message = "El umbral amarillo no puede superar 49")
    private Integer umbralAmarillo;
}
