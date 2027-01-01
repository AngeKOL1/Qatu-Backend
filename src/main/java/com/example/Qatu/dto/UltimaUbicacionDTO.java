package com.example.Qatu.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

// Dónde estuvo por última vez un vendedor que dejó de enviar su ubicación: solo para el admin
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UltimaUbicacionDTO {
    private Integer id;
    private String nombreNegocio;
    private String categoria;
    private String movilidad;
    private Double lat;
    private Double lng;
    private LocalDateTime ultimaVez;
}
