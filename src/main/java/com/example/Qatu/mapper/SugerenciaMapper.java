package com.example.Qatu.mapper;

import java.time.LocalDateTime;
import com.example.Qatu.models.enums.EstadoSugerencia;
import com.example.Qatu.models.Ubicacion;
import com.example.Qatu.models.Zona;
import com.example.Qatu.models.Vendedor;
import org.mapstruct.MappingTarget;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.example.Qatu.dto.SugerenciaResponseDTO;
import com.example.Qatu.models.SugerenciaReasignacion;
import com.example.Qatu.repository.projection.SugerenciaProjection;

@Mapper(componentModel = "spring")
public interface SugerenciaMapper {

    // estado y fechaEnvio los pone @PrePersist
    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "vendedor", source = "vendedor")
    @Mapping(target = "zona", source = "zona")
    @Mapping(target = "ubicacion", source = "ubicacion")
    SugerenciaReasignacion toEntity(Vendedor vendedor, Zona zona, Ubicacion ubicacion);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "estado", source = "estado")
    @Mapping(target = "fechaRespuesta", source = "fechaRespuesta")
    void responder(@MappingTarget SugerenciaReasignacion sugerencia,
            EstadoSugerencia estado, LocalDateTime fechaRespuesta);

    @Mapping(target = "vendedorId",    source = "vendedor.id")
    @Mapping(target = "nombreVendedor",source = "vendedor.nombre")
    @Mapping(target = "zonaId",        source = "zona.id")
    @Mapping(target = "nombreZona",    source = "zona.nombre")
    @Mapping(target = "tipoZona",      source = "zona.tipoZona")
    @Mapping(target = "estado",        source = "estado")
    SugerenciaResponseDTO toResponseDTO(SugerenciaReasignacion sugerencia);

    SugerenciaResponseDTO desdeProyeccion(SugerenciaProjection proyeccion);
}