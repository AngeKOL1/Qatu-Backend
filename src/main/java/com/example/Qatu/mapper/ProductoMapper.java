package com.example.Qatu.mapper;

import com.example.Qatu.dto.ProductoUpdateDTO;
import com.example.Qatu.models.Vendedor;
import org.mapstruct.MappingTarget;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.example.Qatu.dto.ProductoRegisterDTO;
import com.example.Qatu.dto.ProductoResponseDTO;
import com.example.Qatu.models.Producto;
import com.example.Qatu.repository.projection.ProductoProjection;

@Mapper(componentModel = "spring")
public interface ProductoMapper {

    @Mapping(target = "id",            ignore = true)
    @Mapping(target = "activo",        ignore = true)
    @Mapping(target = "fechaCreacion", ignore = true)
    @Mapping(target = "fechaActualizacion", ignore = true)
    @Mapping(target = "nombre",        source = "dto.nombre")
    @Mapping(target = "descripcion",   source = "dto.descripcion")
    @Mapping(target = "vendedor",      source = "vendedor")
    Producto toEntity(ProductoRegisterDTO dto, Vendedor vendedor);

    @Mapping(target = "id",            ignore = true)
    @Mapping(target = "activo",        ignore = true)
    @Mapping(target = "fechaCreacion", ignore = true)
    @Mapping(target = "fechaActualizacion", ignore = true)
    @Mapping(target = "vendedor",      ignore = true)
    void actualizar(@MappingTarget Producto producto, ProductoUpdateDTO dto);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "activo", source = "activo")
    void cambiarActivo(@MappingTarget Producto producto, Boolean activo);

    @Mapping(target = "vendedorId",    source = "vendedor.id")
    @Mapping(target = "nombreVendedor",source = "vendedor.nombre")
    ProductoResponseDTO toResponseDTO(Producto producto);

    ProductoResponseDTO desdeProyeccion(ProductoProjection proyeccion);
}
