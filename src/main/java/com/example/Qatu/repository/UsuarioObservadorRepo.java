package com.example.Qatu.repository;

import java.util.Optional;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.Qatu.models.UsuarioObservador;
import com.example.Qatu.repository.projection.CuentaObservadorProjection;

public interface UsuarioObservadorRepo extends GenericRepo<UsuarioObservador, Integer> {

    // Para autenticación
    Optional<CuentaObservadorProjection> findCuentaByEmail(String email);

    // ── Recuperación de contraseña ────────────────────────────────────────────

    Optional<CuentaObservadorProjection> findFirstCuentaByEmailIgnoreCaseOrderById(String email);

    Optional<CuentaObservadorProjection> findCuentaById(Integer id);

    Optional<CuentaObservadorProjection> findCuentaByDni(String dni);

    // Cambia solo su columna, para no pisar otros datos de la cuenta
    @Transactional
    @Modifying
    @Query(value = "UPDATE usuarios_observadores SET password = :password WHERE id = :id",
            nativeQuery = true)
    void cambiarPassword(@Param("id") Integer id, @Param("password") String password);

    // Busca el email en vendedores, observadores y administradores
    @Query(value = ConsultasCompartidas.EMAIL_EN_USO, nativeQuery = true)
    boolean existsByEmail(@Param("email") String email);

    boolean existsByDni(String dni);

    boolean existsByTelefono(String telefono);
}
