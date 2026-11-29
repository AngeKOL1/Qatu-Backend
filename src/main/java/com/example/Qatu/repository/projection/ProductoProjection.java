package com.example.Qatu.repository.projection;

import java.time.LocalDateTime;

// Producto con el nombre del vendedor, sin cargar sus demás datos
public interface ProductoProjection {
    Integer getId();
    String getNombre();
    Double getPrecio();
    String getDescripcion();
    String getFotoUrl();
    Boolean getActivo();
    Integer getVendedorId();
    String getNombreVendedor();
    LocalDateTime getFechaCreacion();
}
