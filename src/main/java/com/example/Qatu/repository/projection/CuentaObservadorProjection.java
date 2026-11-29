package com.example.Qatu.repository.projection;

import com.example.Qatu.models.enums.EstadoObservador;

// Cuenta de observador: agrega el estado para detectar bloqueos
public interface CuentaObservadorProjection extends CuentaProjection {
    EstadoObservador getEstado();
}
