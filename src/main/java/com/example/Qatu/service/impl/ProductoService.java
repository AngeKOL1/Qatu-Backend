package com.example.Qatu.service.impl;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Qatu.dto.PaginaResponseDTO;
import com.example.Qatu.dto.ProductoRegisterDTO;
import com.example.Qatu.dto.ProductoResponseDTO;
import com.example.Qatu.dto.ProductoUpdateDTO;
import com.example.Qatu.exception.ForbiddenOperationException;
import com.example.Qatu.exception.ModelNotFoundException;
import com.example.Qatu.mapper.ProductoMapper;
import com.example.Qatu.models.Producto;
import com.example.Qatu.models.Vendedor;
import com.example.Qatu.models.enums.EstadoVendedor;
import com.example.Qatu.repository.ProductoRepo;
import com.example.Qatu.repository.VendedorRepo;
import com.example.Qatu.repository.projection.ProductoProjection;
import com.example.Qatu.service.IProductoService;
import com.example.Qatu.util.PaginacionUtils;

import lombok.AllArgsConstructor;

@Service
@AllArgsConstructor
public class ProductoService extends GenericService<Producto, Integer> implements IProductoService {
    private final ProductoRepo repo;
    private final ProductoMapper mapper;
    private final VendedorRepo vendedorRepo;

    @Override
    protected ProductoRepo getRepo() {
        return repo;
    }

    @Override
    public PaginaResponseDTO<ProductoResponseDTO> listarProductosActivos(
            Integer vendedorId, boolean accesoCompleto, int pagina, int tamanio) {

        Pageable pageable = PaginacionUtils.crearPageable(pagina, tamanio);

        // Los demás solo ven el catálogo si el vendedor está activo
        Page<ProductoProjection> page = accesoCompleto
                ? repo.findCatalogo(vendedorId, pageable)
                : repo.findCatalogoPublico(vendedorId, pageable);

        return PaginacionUtils.construir(
                page.map(mapper::desdeProyeccion));
    }

    @Override
    @Transactional
    public ProductoResponseDTO crearProducto(Integer vendedorId, ProductoRegisterDTO dto) {
        Vendedor vendedor = vendedorRepo.findById(vendedorId)
                .orElseThrow(() -> new ModelNotFoundException("Vendedor no encontrado"));

        // Solo vendedores ACTIVOS pueden publicar productos
        exigirActivo(vendedor, "publicar");

        Producto producto = mapper.toEntity(dto);
        producto.setVendedor(vendedor);

        return mapper.toResponseDTO(repo.save(producto));
    }

    @Override
    @Transactional
    public ProductoResponseDTO actualizarProducto(Integer vendedorId, Integer productoId, ProductoUpdateDTO dto) {
        Producto producto = repo.findById(productoId)
                .filter(Producto::getActivo) // un producto eliminado ya no existe
                .orElseThrow(() -> new ModelNotFoundException("Producto no encontrado"));

        // Verificar que el producto pertenece al vendedor autenticado
        if (!producto.getVendedor().getId().equals(vendedorId)) {
            throw new ForbiddenOperationException(
                    "No tienes permiso para editar este producto");
        }
        exigirActivo(producto.getVendedor(), "editar");

        producto.setNombre(dto.getNombre());
        producto.setPrecio(dto.getPrecio());
        producto.setDescripcion(dto.getDescripcion());
        producto.setFotoUrl(dto.getFotoUrl());

        return mapper.toResponseDTO(repo.save(producto));
    }

    @Override
    @Transactional
    public void eliminarProducto(Integer vendedorId, Integer productoId) {
        Producto producto = repo.findById(productoId)
                .filter(Producto::getActivo) // un producto eliminado ya no existe
                .orElseThrow(() -> new ModelNotFoundException("Producto no encontrado"));

        // Verificar que el producto pertenece al vendedor autenticado
        if (!producto.getVendedor().getId().equals(vendedorId)) {
            throw new ForbiddenOperationException(
                    "No tienes permiso para eliminar este producto");
        }
        exigirActivo(producto.getVendedor(), "eliminar");

        // Soft delete — no eliminar físicamente
        producto.setActivo(false);
        repo.save(producto);
    }

    // Una cuenta pendiente o suspendida no puede cambiar su catálogo
    private void exigirActivo(Vendedor vendedor, String accion) {
        if (vendedor.getEstado() != EstadoVendedor.ACTIVO) {
            throw new IllegalArgumentException(
                    "Tu cuenta debe estar activa para " + accion + " productos");
        }
    }
}
