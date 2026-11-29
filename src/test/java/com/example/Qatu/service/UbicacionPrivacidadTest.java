package com.example.Qatu.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.Qatu.config.UmbralConfig;
import com.example.Qatu.dto.UbicacionRequestDTO;
import com.example.Qatu.models.Vendedor;
import com.example.Qatu.models.enums.EstadoVendedor;
import com.example.Qatu.repository.UbicacionRepo;
import com.example.Qatu.repository.VendedorRepo;
import com.example.Qatu.repository.ZonaRepo;
import com.example.Qatu.service.impl.FcmService;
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
    @Mock private UmbralConfig umbralConfig;
    @Mock private ZonaRepo zonaRepo;
    @Mock private FcmService fcmService;

    @InjectMocks private UbicacionService service;

    private Vendedor vendedor;

    @BeforeEach
    void setUp() {
        vendedor = new Vendedor();
        vendedor.setId(1);
        vendedor.setEstado(EstadoVendedor.ACTIVO);

        when(vendedorRepo.findById(1)).thenReturn(Optional.of(vendedor));
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(repo.contarEnRadio100m(anyDouble(), anyDouble())).thenReturn(12);
        when(zonaRepo.findZonasConOcupacionEnPunto(anyDouble(), anyDouble())).thenReturn(List.of());
        when(umbralConfig.getUmbralRojo()).thenReturn(10);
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
    @DisplayName("Un vendedor visible emite su ubicación y la congestión")
    void visible() {
        vendedor.setVisible(true);

        service.actualizarUbicacion(1, new UbicacionRequestDTO(-7.16, -78.5));

        verify(webSocketService).emitirUbicacionActualizada(
                argThat(e -> e.getVendedorId() == 1 && e.getLat() == -7.16 && e.getLng() == -78.5));
        verify(webSocketService).emitirCongestion(any());
        verify(webSocketService, never()).emitirVendedorInactivo(any());
    }
}
