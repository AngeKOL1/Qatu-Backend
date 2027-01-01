package com.example.Qatu.mapper;

import java.time.LocalDateTime;

import org.locationtech.jts.geom.Point;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.example.Qatu.dto.UbicacionEventDTO;
import com.example.Qatu.models.Ubicacion;
import com.example.Qatu.models.Vendedor;
import com.example.Qatu.util.GeoUtils;

@Mapper(componentModel = "spring", imports = GeoUtils.class)
public interface UbicacionMapper {

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "vendedor", source = "vendedor")
    @Mapping(target = "coordenada", source = "coordenada")
    @Mapping(target = "timestamp", source = "timestamp")
    @Mapping(target = "activo", constant = "true")
    Ubicacion toEntity(Vendedor vendedor, Point coordenada, LocalDateTime timestamp);

    // Lo que recibe el mapa en vivo: trae todo lo necesario para dibujar el pin
    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "evento", constant = "UBICACION_ACTUALIZADA")
    @Mapping(target = "vendedorId", source = "vendedor.id")
    @Mapping(target = "nombreNegocio", source = "vendedor.nombre")
    @Mapping(target = "categoria", source = "vendedor.categoria.nombre")
    @Mapping(target = "movilidad", source = "vendedor.tipoMovilidad")
    @Mapping(target = "visible", source = "vendedor.visible")
    @Mapping(target = "lat", expression = "java(GeoUtils.getLat(ubicacion.getCoordenada()))")
    @Mapping(target = "lng", expression = "java(GeoUtils.getLng(ubicacion.getCoordenada()))")
    @Mapping(target = "timestamp", source = "ubicacion.timestamp")
    UbicacionEventDTO toEvento(Vendedor vendedor, Ubicacion ubicacion);
}
