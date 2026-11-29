package com.example.Qatu.service;

import com.example.Qatu.dto.PaginaResponseDTO;
import com.example.Qatu.dto.ProductoRegisterDTO;
import com.example.Qatu.dto.ProductoResponseDTO;
import com.example.Qatu.dto.ProductoUpdateDTO;
import com.example.Qatu.models.Producto;

public interface IProductoService extends IGenericService<Producto, Integer> {
    // accesoCompleto: true para el admin y el propio vendedor.
    // Los demás solo ven el catálogo de vendedores activos.
    PaginaResponseDTO<ProductoResponseDTO> listarProductosActivos(Integer vendedorId, boolean accesoCompleto, int pagina, int tamanio);

    // Solo el vendedor autenticado
    ProductoResponseDTO crearProducto(Integer vendedorId, ProductoRegisterDTO dto);

    ProductoResponseDTO actualizarProducto(Integer vendedorId, Integer productoId, ProductoUpdateDTO dto);

    void eliminarProducto(Integer vendedorId, Integer productoId);
}
