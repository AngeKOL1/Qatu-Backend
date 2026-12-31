package com.example.Qatu.dto;

import com.example.Qatu.dto.validation.MaxBytes;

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
public class CambiarContrasenaDTO {

    @NotBlank(message = "El email es obligatorio")
    @Email(message = "El email no es válido")
    @Size(max = 255, message = "El email no puede superar los 255 caracteres")
    private String email;

    @NotNull(message = "El código es obligatorio")
    @Pattern(regexp = "[0-9]{6}", message = "El código debe tener 6 números")
    @ToString.Exclude
    private String codigo;

    // Los mismos límites que en el registro
    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 8, message = "La contraseña debe tener mínimo 8 caracteres")
    @MaxBytes(value = 72, message = "La contraseña no puede superar los 72 bytes")
    @ToString.Exclude
    private String password;
}
