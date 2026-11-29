package com.example.Qatu.dto;

import com.example.Qatu.dto.validation.DecimalesPermitidos;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductoRegisterDTO {

    @NotBlank(message = "El nombre del producto es obligatorio")
    @Size(max = 100, message = "El nombre no puede superar los 100 caracteres")
    private String nombre;

    @NotNull(message = "El precio del producto es obligatorio")
    @DecimalMin(value = "0.0", inclusive = false, message = "El precio debe ser mayor a 0")
    @DecimalesPermitidos(enteros = 8, decimales = 2,
            message = "El precio admite hasta 8 enteros y 2 decimales")
    private Double precio;

    @Size(max = 200, message = "La descripción no puede superar los 200 caracteres")
    private String descripcion; 

    @Size(max = 200, message = "La URL de la foto no puede superar los 200 caracteres")
    private String fotoUrl;     
}