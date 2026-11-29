package com.example.Qatu.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.Qatu.models.Producto;
import com.example.Qatu.repository.projection.ProductoProjection;

public interface ProductoRepo extends GenericRepo<Producto, Integer> {

    String SELECT_CATALOGO = """
            SELECT p.id AS id, p.nombre AS nombre, p.precio AS precio,
                   p.descripcion AS descripcion, p.fotoUrl AS fotoUrl,
                   p.activo AS activo, v.id AS vendedorId,
                   v.nombre AS nombreVendedor, p.fechaCreacion AS fechaCreacion
            FROM Producto p JOIN p.vendedor v
            WHERE v.id = :vendedorId AND p.activo = true
            """;

    String ORDEN = " ORDER BY p.fechaCreacion DESC, p.id DESC";

    // Catálogo completo: para el admin y el propio vendedor
    @Query(SELECT_CATALOGO + ORDEN)
    Page<ProductoProjection> findCatalogo(
            @Param("vendedorId") Integer vendedorId, Pageable pageable);

    // Catálogo público: solo si el vendedor está activo
    @Query(SELECT_CATALOGO
            + "AND v.estado = com.example.Qatu.models.enums.EstadoVendedor.ACTIVO" + ORDEN)
    Page<ProductoProjection> findCatalogoPublico(
            @Param("vendedorId") Integer vendedorId, Pageable pageable);
}
