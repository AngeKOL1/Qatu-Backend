package com.example.Qatu.mapper;

import java.time.LocalDateTime;

import org.locationtech.jts.geom.Point;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.example.Qatu.models.Ubicacion;
import com.example.Qatu.models.Vendedor;

@Mapper(componentModel = "spring")
public interface UbicacionMapper {

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "vendedor", source = "vendedor")
    @Mapping(target = "coordenada", source = "coordenada")
    @Mapping(target = "timestamp", source = "timestamp")
    @Mapping(target = "activo", constant = "true")
    Ubicacion toEntity(Vendedor vendedor, Point coordenada, LocalDateTime timestamp);
}
