package com.example.Qatu.mapper;

import com.example.Qatu.dto.ReporteRequestDTO;
import com.example.Qatu.models.Vendedor;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.MappingTarget;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.example.Qatu.dto.ReporteResponseDTO;
import com.example.Qatu.models.Reporte;
import com.example.Qatu.repository.projection.ReporteProjection;

@Mapper(componentModel = "spring")
public interface ReporteMapper {

    // estado, createdAt y updatedAt los pone @PrePersist
    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "asunto", source = "dto.asunto")
    @Mapping(target = "descripcion", source = "dto.descripcion")
    @Mapping(target = "vendedor", source = "vendedor")
    Reporte toEntity(ReporteRequestDTO dto, Vendedor vendedor);

    // Sin respuesta nueva (null) se conserva la anterior
    @BeanMapping(ignoreByDefault = true,
            nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "estado", source = "estado")
    @Mapping(target = "respuesta", source = "respuesta")
    void actualizar(@MappingTarget Reporte reporte, String estado, String respuesta);

    @Mapping(target = "vendedorId",     source = "vendedor.id")
    @Mapping(target = "vendedorNombre", source = "vendedor.nombre")
    ReporteResponseDTO toResponseDTO(Reporte reporte);

    ReporteResponseDTO desdeProyeccion(ReporteProjection proyeccion);
}
