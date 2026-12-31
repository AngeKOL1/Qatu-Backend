package com.example.Qatu.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Qatu.config.HeatmapConfig;
import com.example.Qatu.dto.HeatmapPuntoDTO;
import com.example.Qatu.dto.HeatmapResponseDTO;
import com.example.Qatu.dto.UmbralRequestDTO;
import com.example.Qatu.mapper.HeatmapMapper;
import com.example.Qatu.models.UmbralHeatmap;
import com.example.Qatu.repository.AdministradorRepo;
import com.example.Qatu.repository.UbicacionRepo;
import com.example.Qatu.repository.UmbralHeatmapRepo;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class HeatmapService {

    private final UbicacionRepo ubicacionRepo;
    private final UmbralHeatmapRepo umbralRepo;
    private final AdministradorRepo administradorRepo;
    private final HeatmapConfig heatmapConfig;
    private final HeatmapMapper mapper;

    @Transactional(readOnly = true)
    public HeatmapResponseDTO calcularHeatmap() {
        return calcularHeatmap(obtenerUmbral());
    }

    // Devuelve el mapa ya recalculado con los umbrales nuevos
    @Transactional
    public HeatmapResponseDTO actualizarUmbral(UmbralRequestDTO dto, Integer adminId) {
        if (dto.getUmbralAmarillo() >= dto.getUmbralRojo()) {
            throw new IllegalArgumentException(
                "El umbral amarillo debe ser menor que el umbral rojo");
        }
        UmbralHeatmap umbral = obtenerUmbral();
        mapper.actualizar(umbral, dto, LocalDateTime.now(),
                administradorRepo.getReferenceById(adminId));
        umbralRepo.save(umbral);
        log.info("Umbrales actualizados por el administrador {} — rojo={} amarillo={}",
            adminId, umbral.getUmbralRojo(), umbral.getUmbralAmarillo());
        return calcularHeatmap(umbral);
    }

    public UmbralHeatmap obtenerUmbral() {
        return umbralRepo.findById(UmbralHeatmap.ID).orElseThrow(() ->
            new IllegalStateException("Falta la fila de umbral_heatmap (migración V5)"));
    }

    public String determinarNivel(int count, UmbralHeatmap umbral) {
        if (count >= umbral.getUmbralRojo())      return "ROJO";
        if (count >= umbral.getUmbralAmarillo())  return "AMARILLO";
        return "VERDE";
    }

    private HeatmapResponseDTO calcularHeatmap(UmbralHeatmap umbral) {
        List<HeatmapPuntoDTO> puntos = ubicacionRepo
            .findPuntosActivosConDensidad(heatmapConfig.getRadioMetros()).stream()
            .map(fila -> aPunto(fila, umbral))
            .toList();
        return mapper.toResponse(umbral, puntos, LocalDateTime.now());
    }

    private HeatmapPuntoDTO aPunto(Object[] fila, UmbralHeatmap umbral) {
        int count = ((Number) fila[2]).intValue();
        return HeatmapPuntoDTO.builder()
            .lat(((Number) fila[0]).doubleValue())
            .lng(((Number) fila[1]).doubleValue())
            .vendedoresCount(count)
            .nivel(determinarNivel(count, umbral))
            .build();
    }
}
