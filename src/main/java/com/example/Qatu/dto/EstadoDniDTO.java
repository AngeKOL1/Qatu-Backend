package com.example.Qatu.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EstadoDniDTO {
    // false: la app no debe ofrecer la verificación
    private boolean disponible;
    private boolean verificado;
    private LocalDateTime verificadoEn;
}
