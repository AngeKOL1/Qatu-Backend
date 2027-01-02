package com.example.Qatu.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class UsuarioObservadorPerfilDTO {
    private Integer id;
    private String nombre;
    private String dni;
    private String email;
    private String telefono;
    private LocalDate fechaRegistro;
    private LocalDateTime dniVerificadoEn;
}
