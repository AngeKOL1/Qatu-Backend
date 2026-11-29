package com.example.Qatu.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.Qatu.models.Ubicacion;

public interface UbicacionRepo extends GenericRepo<Ubicacion, Integer> {

    // Desactiva las ubicaciones activas del vendedor, sin tocar su historial
    @Modifying
    @Query("""
            UPDATE Ubicacion u SET u.activo = false
            WHERE u.vendedor.id = :vendedorId AND u.activo = true
            """)
    void desactivarPorVendedor(@Param("vendedorId") Integer vendedorId);

    // Ubicación activa más reciente. Usa First porque dos actualizaciones
    // simultáneas pueden dejar más de una activa.
    Optional<Ubicacion> findFirstByVendedorIdAndActivoTrueOrderByTimestampDesc(
            Integer vendedorId);

    // ── Inactividad (job) ─────────────────────────────────────────────────────

    // Vendedores de cualquier estado que se quedan sin ubicación activa reciente
    @Query("""
            SELECT DISTINCT u.vendedor.id FROM Ubicacion u
            WHERE u.activo = true
              AND u.timestamp < :limite
              AND NOT EXISTS (
                  SELECT 1 FROM Ubicacion r
                  WHERE r.vendedor = u.vendedor
                    AND r.activo = true
                    AND r.timestamp >= :limite
              )
            """)
    List<Integer> findVendedoresSinUbicacionReciente(@Param("limite") LocalDateTime limite);

    // Desactiva todas las vencidas, incluidas las duplicadas
    @Modifying
    @Query("""
            UPDATE Ubicacion u SET u.activo = false
            WHERE u.activo = true AND u.timestamp < :limite
            """)
    int desactivarVencidas(@Param("limite") LocalDateTime limite);

    // ── Congestión ────────────────────────────────────────────────────────────

    // Vendedores activos y visibles dentro del radio (en metros)
    @Query(value = ConsultasCompartidas.UBICACIONES_VIGENTES + """
            SELECT COUNT(*) FROM vigentes u
            WHERE ST_DWithin(
                    u.coordenada,
                    ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography,
                    :radio
                )
            """, nativeQuery = true)
    int contarEnRadio(
            @Param("lat") double lat,
            @Param("lng") double lng,
            @Param("radio") double radio);

    // Un punto por celda: ST_SnapToGrid lleva cada ubicación al centro de su celda
    @Query(value = ConsultasCompartidas.UBICACIONES_VIGENTES + """
            , celdas AS (
                SELECT ST_SnapToGrid(
                           u.coordenada::geometry, :radio / 111320.0
                       ) AS centro
                FROM vigentes u
            )
            SELECT ST_Y(c.centro) AS lat,
                   ST_X(c.centro) AS lng,
                   COUNT(*)       AS total
            FROM celdas c
            GROUP BY ST_Y(c.centro), ST_X(c.centro)
            """, nativeQuery = true)
    List<Object[]> findPuntosActivosConDensidad(@Param("radio") double radio);
}
