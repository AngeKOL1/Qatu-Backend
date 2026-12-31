package com.example.Qatu.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.Qatu.dto.ZonaOcupacionProjectionDTO;
import com.example.Qatu.models.Zona;
import com.example.Qatu.models.enums.TipoZona;

// Una zona está vigente si está activa y no ha vencido (sin fecha = permanente).
// La hora la pone la aplicación, igual que al guardar, para no depender de la
// zona horaria de la base.
public interface ZonaRepo extends GenericRepo<Zona, Integer> {

    String VIGENTE = """
            FROM Zona z
            WHERE z.activa = true
              AND (z.fechaExpiracion IS NULL OR z.fechaExpiracion > :ahora)
            """;

    @Query("SELECT z " + VIGENTE)
    List<Zona> findVigentes(@Param("ahora") LocalDateTime ahora);

    @Query("SELECT z " + VIGENTE + "AND z.tipoZona = :tipo")
    List<Zona> findVigentesByTipo(
            @Param("tipo") TipoZona tipo, @Param("ahora") LocalDateTime ahora);

    // ── Zona en la que está un punto ──────────────────────────────────────────

    default List<ZonaOcupacionProjectionDTO> findZonasConOcupacionEnPunto(double lat, double lng) {
        return findZonaConOcupacionEnPunto(lat, lng, LocalDateTime.now());
    }

    // Devuelve como máximo una zona; si se cruzan varias, gana la restringida
    @Query(value = ConsultasCompartidas.UBICACIONES_VIGENTES + """
            SELECT z.id AS id,
                   z.tipo_zona AS tipoZona,
                   z.capacidad_maxima AS capacidadMaxima,
                   (
                       SELECT COUNT(*) FROM vigentes u
                       WHERE ST_Within(
                           u.coordenada::geometry,
                           z.geometria::geometry
                       )
                   ) AS vendedoresActuales
            FROM zonas z
            WHERE z.activa = true
              AND (z.fecha_expiracion IS NULL OR z.fecha_expiracion > :ahora)
              AND ST_Within(
                    ST_SetSRID(ST_MakePoint(:lng, :lat), 4326),
                    z.geometria::geometry
                  )
            ORDER BY CASE WHEN z.tipo_zona = 'RESTRINGIDA' THEN 0 ELSE 1 END, z.id
            LIMIT 1
            """, nativeQuery = true)
    List<ZonaOcupacionProjectionDTO> findZonaConOcupacionEnPunto(
            @Param("lat") double lat,
            @Param("lng") double lng,
            @Param("ahora") LocalDateTime ahora);

    // ── Zona de reasignación más cercana ──────────────────────────────────────

    default List<Zona> findZonasReasignacionDisponibles(double lat, double lng) {
        return findZonaReasignacionMasCercana(lat, lng, LocalDateTime.now());
    }

    // Devuelve como máximo una zona con menos del 40% de su capacidad ocupada
    @Query(value = ConsultasCompartidas.UBICACIONES_VIGENTES + """
            SELECT z.* FROM zonas z
            WHERE z.activa = true
              AND (z.fecha_expiracion IS NULL OR z.fecha_expiracion > :ahora)
              AND z.tipo_zona = 'REASIGNACION'
              AND (
                SELECT COUNT(*) FROM vigentes u
                WHERE ST_Within(
                        u.coordenada::geometry,
                        z.geometria::geometry
                      )
              ) < (z.capacidad_maxima * 0.4)
            ORDER BY ST_Distance(
                z.geometria::geography,
                ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography
            ) ASC, z.id
            LIMIT 1
            """, nativeQuery = true)
    List<Zona> findZonaReasignacionMasCercana(
            @Param("lat") double lat,
            @Param("lng") double lng,
            @Param("ahora") LocalDateTime ahora);
}
