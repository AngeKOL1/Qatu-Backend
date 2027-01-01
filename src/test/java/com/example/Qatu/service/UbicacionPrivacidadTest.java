package com.example.Qatu.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import com.example.Qatu.mapper.UbicacionMapper;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.Qatu.config.HeatmapConfig;
import com.example.Qatu.dto.UbicacionRequestDTO;
import com.example.Qatu.dto.ZonaOcupacionProjectionDTO;
import com.example.Qatu.models.UmbralHeatmap;
import com.example.Qatu.models.Vendedor;
import com.example.Qatu.models.enums.EstadoVendedor;
import com.example.Qatu.models.enums.Movilidad;
import com.example.Qatu.repository.UbicacionRepo;
import com.example.Qatu.repository.VendedorRepo;
import com.example.Qatu.repository.ZonaRepo;
import com.example.Qatu.service.impl.AvisoZonaService;
import com.example.Qatu.service.impl.HeatmapService;
import com.example.Qatu.service.impl.SugerenciaDeReasignacionService;
import com.example.Qatu.service.impl.UbicacionService;

@ExtendWith(MockitoExtension.class)
class UbicacionPrivacidadTest {

    @Mock private UbicacionRepo repo;
    @Mock private VendedorRepo vendedorRepo;
    @Mock private IWebSoketSevice webSocketService;
    @Mock private HeatmapService heatmapService;
    @Mock private SugerenciaDeReasignacionService sugerenciaService;
    @Mock private HeatmapConfig heatmapConfig;
    @Mock private ZonaRepo zonaRepo;
    @Mock private AvisoZonaService avisoZonaService;
    @Spy private UbicacionMapper mapper = Mappers.getMapper(UbicacionMapper.class);

    @InjectMocks private UbicacionService service;

    private Vendedor vendedor;

    @BeforeEach
    void setUp() {
        vendedor = new Vendedor();
        vendedor.setId(1);
        vendedor.setEstado(EstadoVendedor.ACTIVO);

        when(vendedorRepo.findById(1)).thenReturn(Optional.of(vendedor));
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(repo.contarEnRadio(anyDouble(), anyDouble(), eq(250.0))).thenReturn(12);
        when(zonaRepo.findZonasConOcupacionEnPunto(anyDouble(), anyDouble())).thenReturn(List.of());
        lenient().when(heatmapService.obtenerUmbral())
            .thenReturn(new UmbralHeatmap(1, 10, 5, null, null));
        when(heatmapConfig.getRadioMetros()).thenReturn(250); // usa el radio configurado
    }

    @Test
    @DisplayName("Un vendedor oculto no emite coordenadas, pero sigue recibiendo sugerencias")
    void oculto() {
        vendedor.setVisible(false);

        service.actualizarUbicacion(1, new UbicacionRequestDTO(-7.16, -78.5));

        verify(webSocketService).emitirVendedorInactivo(1);
        verifyNoMoreInteractions(webSocketService);
        verify(sugerenciaService).evaluarYEnviarSugerencia(1, -7.16, -78.5);
    }

    @Test
    @DisplayName("Con 5 cupos, el quinto vendedor no recibe aviso y el sexto sí")
    void zonaLlena() {
        ZonaOcupacionProjectionDTO zona = mock(ZonaOcupacionProjectionDTO.class);
        when(zona.getTipoZona()).thenReturn("REASIGNACION");
        when(zona.getCapacidadMaxima()).thenReturn(5);
        when(zona.getVendedoresActuales()).thenReturn(5L);
        when(zonaRepo.findZonasConOcupacionEnPunto(anyDouble(), anyDouble()))
                .thenReturn(List.of(zona));

        service.actualizarUbicacion(1, new UbicacionRequestDTO(-7.16, -78.5));
        verifyNoInteractions(sugerenciaService);

        when(zona.getVendedoresActuales()).thenReturn(6L);
        service.actualizarUbicacion(1, new UbicacionRequestDTO(-7.16, -78.5));
        verify(sugerenciaService).evaluarYEnviarRutaSugerida(1, -7.16, -78.5);
    }

    @Test
    @DisplayName("Un vendedor visible emite su ubicación y la congestión")
    void visible() {
        vendedor.setVisible(true);
        vendedor.setTipoMovilidad(Movilidad.FIJO);

        service.actualizarUbicacion(1, new UbicacionRequestDTO(-7.16, -78.5));

        verify(webSocketService).emitirUbicacionActualizada(
                argThat(e -> e.getVendedorId() == 1 && "FIJO".equals(e.getMovilidad()) && e.getLat() == -7.16 && e.getLng() == -78.5));
        verify(webSocketService).emitirCongestion(any());
        verify(webSocketService, never()).emitirVendedorInactivo(any());
    }
}
