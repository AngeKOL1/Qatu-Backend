package com.example.Qatu.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.Qatu.models.UsuarioObservador;
import com.example.Qatu.repository.projection.CuentaObservadorProjection;

public interface UsuarioObservadorRepo extends GenericRepo<UsuarioObservador, Integer> {

    // Para autenticación
    Optional<CuentaObservadorProjection> findCuentaByEmail(String email);

    // Busca el email en vendedores, observadores y administradores
    @Query(value = ConsultasCompartidas.EMAIL_EN_USO, nativeQuery = true)
    boolean existsByEmail(@Param("email") String email);

    boolean existsByDni(String dni);

    boolean existsByTelefono(String telefono);
}
