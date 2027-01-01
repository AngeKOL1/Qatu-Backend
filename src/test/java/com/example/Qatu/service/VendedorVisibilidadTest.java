package com.example.Qatu.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.Qatu.dto.VendedorResponseDTO;
import com.example.Qatu.mapper.UbicacionMapper;
import com.example.Qatu.mapper.VendedorMapper;
import com.example.Qatu.models.Ubicacion;
import com.example.Qatu.models.Vendedor;
import com.example.Qatu.models.enums.EstadoVendedor;
import com.example.Qatu.models.enums.Movilidad;
import com.example.Qatu.repository.UbicacionRepo;
import com.example.Qatu.repository.VendedorRepo;
import com.example.Qatu.service.impl.VendedorService;
import com.example.Qatu.util.GeoUtils;

@ExtendWith(MockitoExtension.class)
class VendedorVisibilidadTest {

    @Mock
    private VendedorRepo repo;

    @Spy
    private VendedorMapper mapper = Mappers.getMapper(VendedorMapper.class);

    @Spy
    private UbicacionMapper ubicacionMapper = Mappers.getMapper(UbicacionMapper.class);

    @Mock
    private UbicacionRepo ubicacionRepo;

    @Mock
    private IWebSoketSevice webSocketService;

    @InjectMocks
    private VendedorService vendedorService;

    private Vendedor vendedor;

    @BeforeEach
    void setUp() {
        vendedor = new Vendedor();
        vendedor.setId(1);
        vendedor.setNombre("Carlos");
        vendedor.setEstado(EstadoVendedor.ACTIVO);
        vendedor.setVisible(false);
    }

    // ── CASO 1: Activar visibilidad ───────────────────────────────────────────
    @Test
    @DisplayName("Vendedor activo puede activar su visibilidad en el mapa")
    void cambiarVisibilidad_activar() {

        when(repo.findById(1)).thenReturn(Optional.of(vendedor));
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(mapper.toResponseDTO(any())).thenReturn(new VendedorResponseDTO());

        vendedorService.cambiarVisibilidad(1, true);

        assertTrue(vendedor.getVisible());
        verify(repo, times(1)).save(vendedor);
        verify(webSocketService, never()).emitirVendedorInactivo(any());
    }

    @Test
    @DisplayName("Al hacerse visible aparece en el mapa al momento, con su movilidad real")
    void cambiarVisibilidad_apareceAlMomento() {

        vendedor.setTipoMovilidad(Movilidad.CAMIONETA);
        Ubicacion ubicacion = new Ubicacion();
        ubicacion.setCoordenada(GeoUtils.crearPunto(-7.16, -78.5));
        when(repo.findById(1)).thenReturn(Optional.of(vendedor));
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(ubicacionRepo.findFirstByVendedorIdAndActivoTrueOrderByTimestampDesc(1))
                .thenReturn(Optional.of(ubicacion));

        vendedorService.cambiarVisibilidad(1, true);

        verify(webSocketService).emitirUbicacionActualizada(argThat(e ->
                "UBICACION_ACTUALIZADA".equals(e.getEvento())
                        && "CAMIONETA".equals(e.getMovilidad())
                        && e.getVisible() && e.getLat() == -7.16 && e.getLng() == -78.5));
    }

    // ── CASO 2: Desactivar visibilidad ────────────────────────────────────────
    @Test
    @DisplayName("Vendedor puede desactivarse del mapa sin cerrar sesión")
    void cambiarVisibilidad_desactivar() {

        vendedor.setVisible(true);
        when(repo.findById(1)).thenReturn(Optional.of(vendedor));
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(mapper.toResponseDTO(any())).thenReturn(new VendedorResponseDTO());

        vendedorService.cambiarVisibilidad(1, false);

        assertFalse(vendedor.getVisible());
        verify(repo, times(1)).save(vendedor);
        // El pin se retira del mapa al momento
        verify(webSocketService, times(1)).emitirVendedorInactivo(1);
    }

    // ── CASO 3: Cuenta pendiente no puede activarse ───────────────────────────
    @Test
    @DisplayName("Vendedor PENDIENTE no puede aparecer en el mapa")
    void cambiarVisibilidad_cuentaPendiente() {

        vendedor.setEstado(EstadoVendedor.PENDIENTE);
        when(repo.findById(1)).thenReturn(Optional.of(vendedor));

        RuntimeException ex = assertThrows(
            RuntimeException.class,
            () -> vendedorService.cambiarVisibilidad(1, true)
        );

        assertTrue(ex.getMessage().contains("no está aprobada"));
        verify(repo, never()).save(any());
    }

    // ── CASO 4: Cuenta suspendida no puede activarse ──────────────────────────
    @Test
    @DisplayName("Vendedor SUSPENDIDO no puede aparecer en el mapa")
    void cambiarVisibilidad_cuentaSuspendida() {

        vendedor.setEstado(EstadoVendedor.SUSPENDIDO);
        when(repo.findById(1)).thenReturn(Optional.of(vendedor));

        RuntimeException ex = assertThrows(
            RuntimeException.class,
            () -> vendedorService.cambiarVisibilidad(1, true)
        );

        assertTrue(ex.getMessage().contains("no está aprobada"));
        verify(repo, never()).save(any());
    }
}