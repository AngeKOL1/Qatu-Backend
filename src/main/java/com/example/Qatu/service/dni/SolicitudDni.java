package com.example.Qatu.service.dni;

import java.time.Instant;

import lombok.ToString;

// transaccionId se queda en el backend; enlace es lo que abre Perú Pass
public record SolicitudDni(@ToString.Exclude String transaccionId, String enlace, Instant vence) {
}
