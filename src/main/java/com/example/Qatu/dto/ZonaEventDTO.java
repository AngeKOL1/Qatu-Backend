package com.example.Qatu.dto;

import java.time.LocalDateTime;

// Evento de /topic/mapa/zonas
public record ZonaEventDTO(
        String evento,   // ZONA_CREADA | ZONA_ACTUALIZADA | ZONA_DESACTIVADA
        ZonaResponseDTO zona,
        LocalDateTime timestamp) {
}
