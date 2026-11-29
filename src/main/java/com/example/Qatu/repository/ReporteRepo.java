package com.example.Qatu.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.Qatu.models.Reporte;
import com.example.Qatu.repository.projection.ReporteProjection;

public interface ReporteRepo extends GenericRepo<Reporte, Integer> {

    String SELECT_LISTADO = """
            SELECT r.id AS id, v.id AS vendedorId, v.nombre AS vendedorNombre,
                   r.asunto AS asunto, r.descripcion AS descripcion,
                   r.estado AS estado, r.respuesta AS respuesta,
                   r.createdAt AS createdAt, r.updatedAt AS updatedAt
            FROM Reporte r JOIN r.vendedor v
            """;

    String ORDEN = " ORDER BY r.createdAt DESC, r.id DESC";

    @Query(SELECT_LISTADO + ORDEN)
    Page<ReporteProjection> findListado(Pageable pageable);

    @Query(SELECT_LISTADO + "WHERE r.estado = :estado" + ORDEN)
    Page<ReporteProjection> findListadoByEstado(
            @Param("estado") String estado, Pageable pageable);

    @Query(SELECT_LISTADO + "WHERE v.id = :vendedorId" + ORDEN)
    Page<ReporteProjection> findListadoByVendedorId(
            @Param("vendedorId") Integer vendedorId, Pageable pageable);
}
