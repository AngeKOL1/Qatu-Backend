package com.example.Qatu.mapper;

import com.example.Qatu.models.Administrador;
import org.locationtech.jts.geom.Polygon;
import org.mapstruct.MappingTarget;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.example.Qatu.dto.ZonaRequestDTO;
import com.example.Qatu.dto.ZonaResponseDTO;
import com.example.Qatu.models.Zona;

@Mapper(componentModel = "spring")
public interface ZonaMapper {

    @Mapping(target = "id",            ignore = true)
    @Mapping(target = "activa",        ignore = true)
    @Mapping(target = "fechaCreacion", ignore = true)
    @Mapping(target = "nombre",        source = "dto.nombre")
    @Mapping(target = "geometria",     source = "geometria")
    @Mapping(target = "administrador", source = "administrador")
    Zona toEntity(ZonaRequestDTO dto, Polygon geometria, Administrador administrador);

    @Mapping(target = "id",            ignore = true)
    @Mapping(target = "activa",        ignore = true)
    @Mapping(target = "fechaCreacion", ignore = true)
    @Mapping(target = "administrador", ignore = true)
    @Mapping(target = "geometria",     source = "geometria")
    void actualizar(@MappingTarget Zona zona, ZonaRequestDTO dto, Polygon geometria);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "activa", source = "activa")
    void cambiarActiva(@MappingTarget Zona zona, Boolean activa);

    @Mapping(target = "tipoZona",        source = "tipoZona")
    @Mapping(target = "coordenadas",     ignore = true) // se construye en el service
    ZonaResponseDTO toResponseDTO(Zona zona);
}