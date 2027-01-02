package com.example.Qatu.mapper;

import com.example.Qatu.models.enums.EstadoVendedor;
import com.example.Qatu.models.Categoria;
import org.mapstruct.MappingTarget;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.example.Qatu.dto.UltimaUbicacionDTO;
import com.example.Qatu.dto.VendedorMapaDTO;
import com.example.Qatu.dto.VendedorPerfilDTO;
import com.example.Qatu.dto.VendedorPublicoDTO;
import com.example.Qatu.dto.VendedorRegisterDTO;
import com.example.Qatu.dto.VendedorResponseDTO;
import com.example.Qatu.models.Vendedor;
import com.example.Qatu.repository.projection.UltimaUbicacionProjection;
import com.example.Qatu.repository.projection.VendedorMapaProjection;
import com.example.Qatu.util.GeoUtils;
import com.example.Qatu.repository.projection.VendedorProjection;

@Mapper(componentModel = "spring", imports = GeoUtils.class)
public interface VendedorMapper {

    // Mapeamos de VendedorRegisterDTO a Vendedor, ignorando campos que no vienen en
    // el DTO o que se generan automáticamente
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "password", source = "passwordCifrada")
    @Mapping(target = "nombre", source = "dto.nombre")
    @Mapping(target = "descripcion", source = "dto.descripcion")
    @Mapping(target = "estado", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "categoria", source = "categoria")
    @Mapping(target = "productos", ignore = true)
    @Mapping(target = "ubicaciones", ignore = true)
    @Mapping(target = "notificaciones", ignore = true)
    @Mapping(target = "reportes", ignore = true)
    @Mapping(target = "fotoPerfilUrl", ignore = true)
    @Mapping(target = "visible", ignore = true)
    @Mapping(target = "fcmToken", ignore = true)
    @Mapping(target = "avisoZonaId", ignore = true)
    @Mapping(target = "avisoZonaSalida", ignore = true)
    @Mapping(target = "dniVerificadoEn", ignore = true)
    Vendedor toVendedor(VendedorRegisterDTO dto, Categoria categoria, String passwordCifrada);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "estado", source = "estado")
    void cambiarEstado(@MappingTarget Vendedor vendedor, EstadoVendedor estado);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "visible", source = "visible")
    void cambiarVisible(@MappingTarget Vendedor vendedor, Boolean visible);

    // A mano: el código generado no haría nada con null, y null borra el token
    default void cambiarFcmToken(@MappingTarget Vendedor vendedor, String fcmToken) {
        vendedor.setFcmToken(fcmToken);
    }

    // Mapeamos de Vendedor a VendedorResponseDTO, extrayendo el nombre de la
    // categoría
    @Mapping(source = "categoria.nombre", target = "nombreCategoria")
    @Mapping(target = "tipoMovilidad", source = "tipoMovilidad")
    @Mapping(target = "estado", source = "estado")
    VendedorResponseDTO toResponseDTO(Vendedor vendedor);

    VendedorResponseDTO desdeProyeccion(VendedorProjection proyeccion);

    // Versión pública: sin email, teléfono ni estado
    @Mapping(source = "categoria.nombre", target = "nombreCategoria")
    VendedorPublicoDTO toPublicoDTO(Vendedor vendedor);

    @Mapping(target = "lat", ignore = true) // se asigna en el service
    @Mapping(target = "lng", ignore = true) // se asigna en el service
    VendedorMapaDTO toMapaDTO(VendedorMapaProjection proyeccion);

    @Mapping(target = "lat", expression = "java(GeoUtils.getLat(proyeccion.getCoordenada()))")
    @Mapping(target = "lng", expression = "java(GeoUtils.getLng(proyeccion.getCoordenada()))")
    UltimaUbicacionDTO toUltimaUbicacionDTO(UltimaUbicacionProjection proyeccion);

    @Mapping(target = "nombreNegocio", source = "nombre")
    @Mapping(target = "categoria", source = "categoria.nombre")
    @Mapping(target = "movilidad", source = "tipoMovilidad")
    @Mapping(target = "horarioInicio", source = "horarioInicio")
    @Mapping(target = "horarioFin", source = "horarioFin")
    @Mapping(target = "lat", ignore = true) // se asigna en el service
    @Mapping(target = "lng", ignore = true) // se asigna en el service
    VendedorPerfilDTO toPerfilDTO(Vendedor vendedor);
}
