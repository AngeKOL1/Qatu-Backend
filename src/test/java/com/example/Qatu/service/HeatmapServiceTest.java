package com.example.Qatu.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.Qatu.config.HeatmapConfig;
import com.example.Qatu.dto.HeatmapPuntoDTO;
import com.example.Qatu.dto.HeatmapResponseDTO;
import com.example.Qatu.dto.UmbralRequestDTO;
import com.example.Qatu.mapper.HeatmapMapper;
import com.example.Qatu.models.Administrador;
import com.example.Qatu.models.UmbralHeatmap;
import com.example.Qatu.repository.AdministradorRepo;
import com.example.Qatu.repository.UbicacionRepo;
import com.example.Qatu.repository.UmbralHeatmapRepo;
import com.example.Qatu.service.impl.HeatmapService;

@ExtendWith(MockitoExtension.class)
class HeatmapServiceTest {

    @Mock
    private UbicacionRepo ubicacionRepo;
    @Mock
    private UmbralHeatmapRepo umbralRepo;
    @Mock
    private AdministradorRepo administradorRepo;
    @Mock
    private HeatmapConfig heatmapConfig;
    @Spy
    private HeatmapMapper mapper = Mappers.getMapper(HeatmapMapper.class);

    @InjectMocks
    private HeatmapService heatmapService;

    private final UmbralHeatmap umbral = new UmbralHeatmap(1, 10, 5, null, null);

    @BeforeEach
    void setUp() {
        lenient().when(umbralRepo.findById(1)).thenReturn(Optional.of(umbral));
    }

    // ══ calcularHeatmap ═══════════════════════════════════════════════════════

    @Test
    @DisplayName("Calcula heatmap correctamente con puntos activos")
    void calcularHeatmap_exitoso() {
        when(heatmapConfig.getRadioMetros()).thenReturn(100);

        Object[] punto1 = { -7.1638, -78.5001, 12 };
        Object[] punto2 = { -7.1645, -78.5010, 7 };
        Object[] punto3 = { -7.1650, -78.5020, 3 };

        List<Object[]> rawData = new ArrayList<>();
        rawData.add(punto1);
        rawData.add(punto2);
        rawData.add(punto3);

        when(ubicacionRepo.findPuntosActivosConDensidad(100)).thenReturn(rawData);

        HeatmapResponseDTO resultado = heatmapService.calcularHeatmap();

        assertNotNull(resultado);
        assertEquals(3, resultado.getPuntos().size());
        assertEquals(10, resultado.getUmbralRojo());
        assertEquals(5, resultado.getUmbralAmarillo());
        assertNotNull(resultado.getCalculadoEn());

        assertEquals("ROJO", resultado.getPuntos().get(0).getNivel());
        assertEquals("AMARILLO", resultado.getPuntos().get(1).getNivel());
        assertEquals("VERDE", resultado.getPuntos().get(2).getNivel());
    }

    @Test
    @DisplayName("Devuelve lista vacía si no hay vendedores activos")
    void calcularHeatmap_sinVendedores() {
        when(heatmapConfig.getRadioMetros()).thenReturn(100);
        when(ubicacionRepo.findPuntosActivosConDensidad(100)).thenReturn(List.of());

        HeatmapResponseDTO resultado = heatmapService.calcularHeatmap();

        assertNotNull(resultado);
        assertTrue(resultado.getPuntos().isEmpty());
    }

    @Test
    @DisplayName("Mapea correctamente lat, lng y count de cada punto")
    void calcularHeatmap_mapeoCorrectoDeAtributos() {
        when(heatmapConfig.getRadioMetros()).thenReturn(100);

        Object[] punto = { -7.1638, -78.5001, 6 };
        List<Object[]> rawData = new ArrayList<>();
        rawData.add(punto);

        when(ubicacionRepo.findPuntosActivosConDensidad(100)).thenReturn(rawData);

        HeatmapResponseDTO resultado = heatmapService.calcularHeatmap();

        HeatmapPuntoDTO p = resultado.getPuntos().get(0);
        assertEquals(-7.1638, p.getLat(), 0.0001);
        assertEquals(-78.5001, p.getLng(), 0.0001);
        assertEquals(6, p.getVendedoresCount());
        assertEquals("AMARILLO", p.getNivel());
    }

    @Test
    @DisplayName("Incluye los umbrales actuales en la respuesta")
    void calcularHeatmap_incluyeUmbralesEnRespuesta() {
        when(heatmapConfig.getRadioMetros()).thenReturn(100);
        when(ubicacionRepo.findPuntosActivosConDensidad(100)).thenReturn(List.of());

        HeatmapResponseDTO resultado = heatmapService.calcularHeatmap();

        assertEquals(10, resultado.getUmbralRojo());
        assertEquals(5, resultado.getUmbralAmarillo());
    }

    // ══ determinarNivel ═══════════════════════════════════════════════════════

    @Test
    @DisplayName("Devuelve ROJO cuando count supera el umbral rojo")
    void determinarNivel_rojo() {

        assertEquals("ROJO", heatmapService.determinarNivel(10, umbral));
        assertEquals("ROJO", heatmapService.determinarNivel(15, umbral));
        assertEquals("ROJO", heatmapService.determinarNivel(100, umbral));
    }

    @Test
    @DisplayName("Devuelve AMARILLO cuando count está entre umbrales")
    void determinarNivel_amarillo() {

        assertEquals("AMARILLO", heatmapService.determinarNivel(5, umbral));
        assertEquals("AMARILLO", heatmapService.determinarNivel(7, umbral));
        assertEquals("AMARILLO", heatmapService.determinarNivel(9, umbral));
    }

    @Test
    @DisplayName("Devuelve VERDE cuando count está por debajo del umbral amarillo")
    void determinarNivel_verde() {

        assertEquals("VERDE", heatmapService.determinarNivel(0, umbral));
        assertEquals("VERDE", heatmapService.determinarNivel(1, umbral));
        assertEquals("VERDE", heatmapService.determinarNivel(4, umbral));
    }

    @Test
    @DisplayName("Exactamente en el umbral rojo devuelve ROJO")
    void determinarNivel_exactamenteEnUmbralRojo() {

        assertEquals("ROJO", heatmapService.determinarNivel(10, umbral));
    }

    @Test
    @DisplayName("Exactamente en el umbral amarillo devuelve AMARILLO")
    void determinarNivel_exactamenteEnUmbralAmarillo() {

        assertEquals("AMARILLO", heatmapService.determinarNivel(5, umbral));
    }

    // ══ actualizarUmbral ══════════════════════════════════════════════════════

    @Test
    @DisplayName("Guarda los umbrales con quién y cuándo, y devuelve el mapa recalculado")
    void actualizarUmbral_exitoso() {
        Administrador admin = new Administrador();
        admin.setId(7);
        when(administradorRepo.getReferenceById(7)).thenReturn(admin);
        when(heatmapConfig.getRadioMetros()).thenReturn(100);
        when(ubicacionRepo.findPuntosActivosConDensidad(100))
                .thenReturn(List.<Object[]>of(new Object[] { -7.16, -78.5, 12 }));

        HeatmapResponseDTO resultado =
                heatmapService.actualizarUmbral(new UmbralRequestDTO(15, 8), 7);

        verify(umbralRepo).save(umbral);
        assertEquals(1, umbral.getId());
        assertEquals(15, umbral.getUmbralRojo());
        assertEquals(8, umbral.getUmbralAmarillo());
        assertNotNull(umbral.getActualizadoEn());
        assertSame(admin, umbral.getAdministrador());
        assertEquals(15, resultado.getUmbralRojo());
        assertEquals(8, resultado.getUmbralAmarillo());
        assertEquals("AMARILLO", resultado.getPuntos().get(0).getNivel()); // antes ROJO
    }

    @ParameterizedTest
    @CsvSource({ "5,10", "10,10", "3,8" })
    @DisplayName("No guarda nada si el amarillo no es menor que el rojo")
    void actualizarUmbral_ordenInvalido(int rojo, int amarillo) {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> heatmapService.actualizarUmbral(new UmbralRequestDTO(rojo, amarillo), 7));

        assertEquals("El umbral amarillo debe ser menor que el umbral rojo", ex.getMessage());
        verify(umbralRepo, never()).save(any());
        assertEquals(10, umbral.getUmbralRojo());
    }
}
