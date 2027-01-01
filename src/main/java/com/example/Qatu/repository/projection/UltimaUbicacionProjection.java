package com.example.Qatu.repository.projection;

import java.time.LocalDateTime;

import org.locationtech.jts.geom.Point;

import com.example.Qatu.models.enums.Movilidad;

// Vendedor visible con su última ubicación, que ya no está vigente
public interface UltimaUbicacionProjection {
    Integer getId();
    String getNombreNegocio();
    String getCategoria();
    Movilidad getMovilidad();
    Point getCoordenada();
    LocalDateTime getUltimaVez();
}
