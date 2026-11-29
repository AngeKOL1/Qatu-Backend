package com.example.Qatu.dto;

import java.time.LocalDateTime;
import java.time.LocalTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

// VendedorPublicoDTO.java — lo que ven otros usuarios: sin email, teléfono ni estado
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VendedorPublicoDTO {
    private Integer id;
    private String nombre;
    private String descripcion;
    private String tipoMovilidad;
    private LocalTime horarioInicio;
    private LocalTime horarioFin;
    private String fotoPerfilUrl;
    private String nombreCategoria;
    private LocalDateTime createdAt;
}
