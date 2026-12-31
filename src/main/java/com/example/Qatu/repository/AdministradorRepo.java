package com.example.Qatu.repository;

import java.util.Optional;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import com.example.Qatu.models.Administrador;
import com.example.Qatu.repository.projection.CuentaProjection;

public interface AdministradorRepo extends GenericRepo<Administrador, Integer> {

    // Para autenticación
    Optional<CuentaProjection> findCuentaByEmail(String email);

    // ── Recuperación de contraseña ────────────────────────────────────────────

    Optional<CuentaProjection> findFirstCuentaByEmailIgnoreCaseOrderById(String email);

    Optional<CuentaProjection> findCuentaById(Integer id);

    // Cambia solo su columna, para no pisar otros datos de la cuenta
    @Transactional
    @Modifying
    @Query(value = "UPDATE administradores SET password = :password WHERE id = :id",
            nativeQuery = true)
    void cambiarPassword(@Param("id") Integer id, @Param("password") String password);
}
