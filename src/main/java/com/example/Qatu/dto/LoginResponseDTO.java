package com.example.Qatu.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponseDTO {

    @ToString.Exclude
    private String token;
    private Integer id;
    private String nombre;
    private String email;
    private String rol;  // VENDEDOR | USUARIO_OBSERVADOR | ADMIN
}
