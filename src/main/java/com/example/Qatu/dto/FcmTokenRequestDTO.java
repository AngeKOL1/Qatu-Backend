package com.example.Qatu.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class FcmTokenRequestDTO {

    // null = borrar el token (cierre de sesión)
    @Size(max = 500, message = "El token no puede superar los 500 caracteres")
    @Pattern(regexp = "(?s).*[^\\s].*", message = "El token no puede estar vacío")
    @ToString.Exclude
    private String fcmToken;
}
