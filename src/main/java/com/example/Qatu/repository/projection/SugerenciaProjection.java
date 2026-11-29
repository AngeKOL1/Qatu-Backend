package com.example.Qatu.repository.projection;

import java.time.LocalDateTime;
import com.example.Qatu.models.enums.EstadoSugerencia;
import com.example.Qatu.models.enums.TipoZona;

// Sugerencia con los nombres de vendedor y zona, sin cargar el polígono
public interface SugerenciaProjection {
    Integer getId();
    Integer getVendedorId();
    String getNombreVendedor();
    Integer getZonaId();
    String getNombreZona();
    TipoZona getTipoZona();
    EstadoSugerencia getEstado();
    LocalDateTime getFechaEnvio();
    LocalDateTime getFechaRespuesta();
}
