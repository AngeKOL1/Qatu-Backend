package com.example.Qatu.repository.projection;

import java.time.LocalDateTime;
import java.time.LocalTime;
import com.example.Qatu.models.enums.EstadoVendedor;
import com.example.Qatu.models.enums.Movilidad;

// Vendedor para listados: sin contraseña, DNI ni token FCM
public interface VendedorProjection {
    Integer getId();
    String getNombre();
    String getEmail();
    String getTelefono();
    String getDescripcion();
    Movilidad getTipoMovilidad();
    EstadoVendedor getEstado();
    Boolean getVisible();
    LocalTime getHorarioInicio();
    LocalTime getHorarioFin();
    String getFotoPerfilUrl();
    String getNombreCategoria();
    LocalDateTime getCreatedAt();
    LocalDateTime getDniVerificadoEn();
}
