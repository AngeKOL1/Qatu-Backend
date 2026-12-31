package com.example.Qatu.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import com.example.Qatu.dto.HeatmapPuntoDTO;
import com.example.Qatu.dto.HeatmapResponseDTO;
import com.example.Qatu.dto.UmbralRequestDTO;
import com.example.Qatu.models.Administrador;
import com.example.Qatu.models.UmbralHeatmap;

@Mapper(componentModel = "spring")
public interface HeatmapMapper {

    @Mapping(target = "id", ignore = true)
    void actualizar(@MappingTarget UmbralHeatmap umbral, UmbralRequestDTO dto,
            LocalDateTime actualizadoEn, Administrador administrador);

    HeatmapResponseDTO toResponse(UmbralHeatmap umbral, List<HeatmapPuntoDTO> puntos,
            LocalDateTime calculadoEn);
}
