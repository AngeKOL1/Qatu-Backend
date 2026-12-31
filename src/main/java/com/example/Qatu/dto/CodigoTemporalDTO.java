package com.example.Qatu.dto;

import java.time.LocalDateTime;

// El código solo se muestra esta vez: en la base queda cifrado
public record CodigoTemporalDTO(String codigo, LocalDateTime venceEn) {
}
