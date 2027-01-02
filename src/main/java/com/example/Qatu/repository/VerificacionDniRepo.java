package com.example.Qatu.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.example.Qatu.models.VerificacionDni;
import com.example.Qatu.models.enums.EstadoVerificacionDni;
import com.example.Qatu.models.enums.RolCuenta;

public interface VerificacionDniRepo extends GenericRepo<VerificacionDni, Integer> {

    // Solo la cuenta que la inició puede consultarla
    Optional<VerificacionDni> findByIdAndRolAndCuentaId(Integer id, RolCuenta rol, Integer cuentaId);

    // 0 si otra petición ya la resolvió
    @Transactional
    @Modifying
    @Query("""
            UPDATE VerificacionDni v SET v.estado = :estado, v.resueltoEn = :ahora, v.firma = :firma
            WHERE v.id = :id AND v.estado = com.example.Qatu.models.enums.EstadoVerificacionDni.PENDIENTE
            """)
    int resolver(@Param("id") Integer id, @Param("estado") EstadoVerificacionDni estado,
            @Param("ahora") LocalDateTime ahora, @Param("firma") String firma);
}
