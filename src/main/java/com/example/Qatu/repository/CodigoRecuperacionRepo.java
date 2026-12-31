package com.example.Qatu.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.example.Qatu.models.CodigoRecuperacion;
import com.example.Qatu.models.enums.RolCuenta;

public interface CodigoRecuperacionRepo extends GenericRepo<CodigoRecuperacion, Integer> {

    // Un código nuevo reemplaza a los anteriores de la misma cuenta
    Optional<CodigoRecuperacion> findFirstByRolAndCuentaIdOrderByIdDesc(RolCuenta rol, Integer cuentaId);

    // 0 si ya no se puede usar. Al sumarlo en la base, varias peticiones a la vez
    // no superan el máximo de intentos
    @Transactional
    @Modifying
    @Query("""
            UPDATE CodigoRecuperacion c SET c.intentos = c.intentos + 1
            WHERE c.id = :id AND c.usadoEn IS NULL AND c.venceEn > :ahora AND c.intentos < :maximo
            """)
    int contarIntento(@Param("id") Integer id, @Param("ahora") LocalDateTime ahora, @Param("maximo") int maximo);

    // 0 si otra petición ya lo usó
    @Transactional
    @Modifying
    @Query("UPDATE CodigoRecuperacion c SET c.usadoEn = :ahora WHERE c.id = :id AND c.usadoEn IS NULL")
    int marcarUsado(@Param("id") Integer id, @Param("ahora") LocalDateTime ahora);
}
