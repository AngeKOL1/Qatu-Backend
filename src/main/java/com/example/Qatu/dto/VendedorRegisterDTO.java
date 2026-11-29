package com.example.Qatu.dto;

import java.time.LocalTime;

import com.example.Qatu.dto.validation.HorarioValido;
import com.example.Qatu.dto.validation.MaxBytes;
import com.example.Qatu.models.enums.Movilidad;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
@HorarioValido
public class VendedorRegisterDTO {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100, message = "El nombre no puede superar los 100 caracteres")
    private String nombre;

    @Email(message = "El email no es válido")
    @NotBlank(message = "El email es obligatorio")
    @Size(max = 255, message = "El email no puede superar los 255 caracteres")
    private String email;

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 8, message = "La contraseña debe tener mínimo 8 caracteres")
    @MaxBytes(value = 72, message = "La contraseña no puede superar los 72 bytes")
    @ToString.Exclude
    private String password;

    @NotBlank(message = "La confirmación de la contraseña es obligatoria")
    @Size(min = 8, message = "La confirmación de la contraseña debe tener mínimo 8 caracteres")
    @ToString.Exclude
    private String confirmPassword;

    @NotBlank(message = "El DNI es obligatorio")
    @Pattern(regexp = "[0-9]{8}", message = "El DNI debe tener exactamente 8 dígitos")
    private String dni;

    @NotBlank(message = "El teléfono es obligatorio")
    @Pattern(regexp = "[0-9]{9}", message = "El teléfono debe tener exactamente 9 dígitos")
    private String telefono;

    @Size(max = 255, message = "La descripción no puede superar los 255 caracteres")
    private String descripcion;

    @NotNull(message = "El tipo de movilidad es obligatorio")
    private Movilidad tipoMovilidad;

    @NotNull(message = "El horario de inicio es obligatorio")
    private LocalTime horarioInicio;

    @NotNull(message = "El horario de fin es obligatorio")
    private LocalTime horarioFin;

    @NotBlank(message = "La categoría es obligatoria")
    private String nombreCategoria;
}

