package com.example.Qatu.repository.projection;

import java.time.LocalDateTime;

// Reporte con el nombre del vendedor, sin cargar sus demás datos
public interface ReporteProjection {
    Integer getId();
    Integer getVendedorId();
    String getVendedorNombre();
    String getAsunto();
    String getDescripcion();
    String getEstado();
    String getRespuesta();
    LocalDateTime getCreatedAt();
    LocalDateTime getUpdatedAt();
}
