package com.example.Qatu.repository.projection;

import org.locationtech.jts.geom.Point;
import com.example.Qatu.models.enums.Movilidad;

// Vendedor con su ubicación vigente, en una sola consulta
public interface VendedorMapaProjection {
    Integer getId();
    String getNombreNegocio();
    String getCategoria();
    Movilidad getMovilidad();
    Boolean getVisible();
    Point getCoordenada();
}
