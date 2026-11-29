package com.example.Qatu.repository;

import java.time.LocalDateTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.Qatu.models.SugerenciaReasignacion;
import com.example.Qatu.repository.projection.SugerenciaProjection;

public interface SugerenciaReasignacionRepo extends GenericRepo<SugerenciaReasignacion, Integer> {

    // Cooldown: cuenta cualquier sugerencia reciente, aunque ya se haya respondido
    boolean existsByVendedorIdAndFechaEnvioAfter(Integer vendedorId, LocalDateTime limite);

    // Historial de sugerencias de un vendedor
    @Query("""
            SELECT s.id AS id, v.id AS vendedorId, v.nombre AS nombreVendedor,
                   z.id AS zonaId, z.nombre AS nombreZona, z.tipoZona AS tipoZona,
                   s.estado AS estado, s.fechaEnvio AS fechaEnvio,
                   s.fechaRespuesta AS fechaRespuesta
            FROM SugerenciaReasignacion s JOIN s.vendedor v JOIN s.zona z
            WHERE v.id = :vendedorId
            ORDER BY s.fechaEnvio DESC, s.id DESC
            """)
    Page<SugerenciaProjection> findByVendedorIdOrderByFechaEnvioDesc(
            @Param("vendedorId") Integer vendedorId, Pageable pageable);
}
