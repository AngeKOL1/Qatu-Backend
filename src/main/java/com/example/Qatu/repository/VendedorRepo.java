package com.example.Qatu.repository;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.jpa.repository.Modifying;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.Qatu.models.Vendedor;
import com.example.Qatu.models.enums.EstadoVendedor;
import com.example.Qatu.repository.projection.CuentaProjection;
import com.example.Qatu.repository.projection.UltimaUbicacionProjection;
import com.example.Qatu.repository.projection.VendedorMapaProjection;
import com.example.Qatu.repository.projection.VendedorProjection;

public interface VendedorRepo extends GenericRepo<Vendedor, Integer> {

    String SELECT_LISTADO = """
            SELECT v.id AS id, v.nombre AS nombre, v.email AS email,
                   v.telefono AS telefono, v.descripcion AS descripcion,
                   v.tipoMovilidad AS tipoMovilidad, v.estado AS estado,
                   v.visible AS visible, v.horarioInicio AS horarioInicio,
                   v.horarioFin AS horarioFin, v.fotoPerfilUrl AS fotoPerfilUrl,
                   c.nombre AS nombreCategoria, v.createdAt AS createdAt,
                   v.dniVerificadoEn AS dniVerificadoEn
            FROM Vendedor v JOIN v.categoria c
            """;

    // Vendedores activos y visibles con su ubicación activa más reciente.
    // Los que no tienen ubicación activa no aparecen en el mapa.
    String SELECT_MAPA = """
            SELECT v.id AS id, v.nombre AS nombreNegocio, c.nombre AS categoria,
                   v.tipoMovilidad AS movilidad, v.visible AS visible,
                   u.coordenada AS coordenada
            FROM Vendedor v
            JOIN v.categoria c
            JOIN Ubicacion u ON u.vendedor = v
            WHERE v.estado = com.example.Qatu.models.enums.EstadoVendedor.ACTIVO
              AND v.visible = true
              AND u.activo = true
              AND NOT EXISTS (
                  SELECT 1 FROM Ubicacion r
                  WHERE r.vendedor = v
                    AND r.activo = true
                    AND (r.timestamp > u.timestamp
                         OR (r.timestamp = u.timestamp AND r.id > u.id))
              )
            """;

    // Busca el email en vendedores, observadores y administradores
    @Query(value = ConsultasCompartidas.EMAIL_EN_USO, nativeQuery = true)
    boolean existsByEmail(@Param("email") String email);

    boolean existsByDni(String dni);

    boolean existsByTelefono(String telefono);

    // Para autenticación
    Optional<CuentaProjection> findCuentaByEmail(String email);

    // ── Recuperación de contraseña ────────────────────────────────────────────

    Optional<CuentaProjection> findFirstCuentaByEmailIgnoreCaseOrderById(String email);

    Optional<CuentaProjection> findCuentaById(Integer id);

    Optional<CuentaProjection> findCuentaByDni(String dni);

    // El teléfono deja de recibir avisos hasta que se inicie sesión de nuevo en él
    @Transactional
    @Modifying
    @Query(value = "UPDATE vendedores SET password = :password, fcm_token = NULL WHERE id = :id",
            nativeQuery = true)
    void cambiarPassword(@Param("id") Integer id, @Param("password") String password);

    // ── Listados ──────────────────────────────────────────────────────────────

    @Query(SELECT_LISTADO + "ORDER BY v.createdAt DESC, v.id DESC")
    Page<VendedorProjection> findListado(Pageable pageable);

    // Por estado (PENDIENTE, ACTIVO, SUSPENDIDO)
    @Query(SELECT_LISTADO + "WHERE v.estado = :estado ORDER BY v.createdAt DESC, v.id DESC")
    Page<VendedorProjection> findListadoByEstado(
            @Param("estado") EstadoVendedor estado, Pageable pageable);

    // ── Mapa ──────────────────────────────────────────────────────────────────

    @Query(SELECT_MAPA + "ORDER BY v.id")
    Page<VendedorMapaProjection> findEnMapa(Pageable pageable);

    @Query(SELECT_MAPA + "AND LOWER(c.nombre) = LOWER(:categoria) ORDER BY v.id")
    Page<VendedorMapaProjection> findEnMapaByCategoria(
            @Param("categoria") String categoria, Pageable pageable);

    // Solo para el admin: activos que no se ocultaron, pero dejaron de enviar su
    // ubicación. Quien eligió ocultarse nunca sale. El id mayor es la última ubicación.
    @Query("""
            SELECT v.id AS id, v.nombre AS nombreNegocio, c.nombre AS categoria,
                   v.tipoMovilidad AS movilidad, u.coordenada AS coordenada,
                   u.timestamp AS ultimaVez
            FROM Vendedor v
            JOIN v.categoria c
            JOIN Ubicacion u ON u.vendedor = v
            WHERE v.estado = com.example.Qatu.models.enums.EstadoVendedor.ACTIVO
              AND v.visible = true
              AND u.activo = false
              AND u.id IN (SELECT MAX(r.id) FROM Ubicacion r GROUP BY r.vendedor.id)
            ORDER BY v.id
            """)
    Page<UltimaUbicacionProjection> findSinSenal(Pageable pageable);

    // ── Avisos de zona restringida ────────────────────────────────────────────
    // Cambian solo sus columnas, para no pisar otros cambios del vendedor

    @Transactional
    @Modifying
    @Query(value = """
            UPDATE vendedores SET aviso_zona_id = :zonaId, aviso_zona_salida = NULL
            WHERE id = :id
            """, nativeQuery = true)
    void marcarAvisoZona(@Param("id") Integer id, @Param("zonaId") Integer zonaId);

    @Transactional
    @Modifying
    @Query(value = "UPDATE vendedores SET aviso_zona_salida = :ahora WHERE id = :id",
            nativeQuery = true)
    void marcarSalidaZona(@Param("id") Integer id, @Param("ahora") LocalDateTime ahora);

    // El token ya no sirve. Si el teléfono registró otro mientras tanto, se conserva
    @Transactional
    @Modifying
    @Query(value = "UPDATE vendedores SET fcm_token = NULL WHERE id = :id AND fcm_token = :token",
            nativeQuery = true)
    void borrarFcmToken(@Param("id") Integer id, @Param("token") String token);

    // Un teléfono recibe solo los avisos de la última cuenta que inició sesión en él
    @Transactional
    @Modifying
    @Query(value = "UPDATE vendedores SET fcm_token = NULL WHERE id <> :id AND fcm_token = :token",
            nativeQuery = true)
    void quitarFcmTokenDeOtros(@Param("id") Integer id, @Param("token") String token);

    // ── Verificación del DNI ──────────────────────────────────────────────────

    // Comprueba otra vez el DNI: solo se marca la cuenta que tiene el que confirmó RENIEC
    @Transactional
    @Modifying
    @Query(value = "UPDATE vendedores SET dni_verificado_en = :ahora WHERE id = :id AND dni = :dni",
            nativeQuery = true)
    int marcarDniVerificado(@Param("id") Integer id, @Param("dni") String dni,
            @Param("ahora") LocalDateTime ahora);
}
