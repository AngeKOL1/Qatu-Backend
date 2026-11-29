package com.example.Qatu.repository;

import java.util.Optional;

import com.example.Qatu.models.Administrador;
import com.example.Qatu.repository.projection.CuentaProjection;

public interface AdministradorRepo extends GenericRepo<Administrador, Integer> {

    // Para autenticación
    Optional<CuentaProjection> findCuentaByEmail(String email);
}
