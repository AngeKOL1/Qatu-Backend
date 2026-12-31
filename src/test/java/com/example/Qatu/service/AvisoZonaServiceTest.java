package com.example.Qatu.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Optional;
import java.util.Queue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.TaskScheduler;

import com.example.Qatu.models.Vendedor;
import com.example.Qatu.repository.VendedorRepo;
import com.example.Qatu.repository.ZonaRepo;
import com.example.Qatu.service.impl.AvisoZonaService;
import com.example.Qatu.service.impl.FcmService;
import com.example.Qatu.service.impl.FcmService.Resultado;

class AvisoZonaServiceTest {

    private final VendedorRepo vendedorRepo = mock(VendedorRepo.class);
    private final ZonaRepo zonaRepo = mock(ZonaRepo.class);
    private final FcmService fcm = mock(FcmService.class);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final Queue<Runnable> tareas = new ArrayDeque<>();
    private final AvisoZonaService servicio =
            new AvisoZonaService(vendedorRepo, zonaRepo, fcm, scheduler);
    private final Vendedor vendedor = new Vendedor();

    @BeforeEach
    void preparar() {
        vendedor.setId(1);
        vendedor.setFcmToken("token");
        when(vendedorRepo.findById(1)).thenReturn(Optional.of(vendedor));
        when(zonaRepo.findZonasReasignacionDisponibles(anyDouble(), anyDouble())).thenReturn(List.of());
        when(scheduler.schedule(any(Runnable.class), any(Instant.class))).thenAnswer(i -> {
            tareas.add(i.getArgument(0));
            return null;
        });
        // Lo que haría la base
        doAnswer(i -> {
            vendedor.setAvisoZonaId(i.getArgument(1));
            vendedor.setAvisoZonaSalida(null);
            return null;
        }).when(vendedorRepo).marcarAvisoZona(anyInt(), anyInt());
        doAnswer(i -> {
            vendedor.setAvisoZonaSalida(i.getArgument(1));
            return null;
        }).when(vendedorRepo).marcarSalidaZona(anyInt(), any());
        responde(Resultado.ENVIADO);
    }

    private void responde(Resultado primero, Resultado... demas) {
        when(fcm.enviarNotificacion(any(), any(), any(), any())).thenReturn(primero, demas);
    }

    private void entra(int zona) {
        servicio.entrarEnZonaRestringida(vendedor, zona, -7.16, -78.5);
    }

    private void ejecutarTareas() {
        while (!tareas.isEmpty()) {
            tareas.poll().run();
        }
    }

    private void avisosEnviados(int veces) {
        verify(fcm, times(veces)).enviarNotificacion(
                eq("token"), eq("Zona restringida"), any(), eq("ZONA_RESTRINGIDA"));
    }

    @Test
    void avisaUnaSolaVezMientrasSigueDentro() {
        for (int i = 0; i < 5; i++) {
            entra(7);
            ejecutarTareas();
        }
        avisosEnviados(1);
    }

    @Test
    void variasUbicacionesDuranteElEnvioNoLoDuplican() {
        entra(7);
        entra(7);
        ejecutarTareas();
        avisosEnviados(1);
    }

    @Test
    void avisaDeNuevoAlVolverOAlCambiarDeZona() {
        entra(7);
        ejecutarTareas();
        servicio.fueraDeZonaRestringida(vendedor);
        vendedor.setAvisoZonaSalida(LocalDateTime.now().minusMinutes(6));
        entra(7);
        ejecutarTareas();
        avisosEnviados(2);
        entra(8);
        ejecutarTareas();
        avisosEnviados(3);
    }

    @Test
    void unaOscilacionDelGpsEnElBordeNoRepiteElAviso() {
        entra(7);
        ejecutarTareas();
        servicio.fueraDeZonaRestringida(vendedor);
        entra(7);
        ejecutarTareas();
        avisosEnviados(1);
    }

    @Test
    void unEnvioFallidoSeReintentaYNoCuentaComoEnviado() {
        responde(Resultado.FALLIDO, Resultado.FALLIDO, Resultado.FALLIDO, Resultado.ENVIADO);
        entra(7);
        ejecutarTareas();
        avisosEnviados(3);
        verify(vendedorRepo, never()).marcarAvisoZona(anyInt(), anyInt());

        entra(7);
        ejecutarTareas();
        avisosEnviados(4);
        verify(vendedorRepo).marcarAvisoZona(1, 7);
    }

    @Test
    void noReintentaSiElVendedorYaSalio() {
        responde(Resultado.FALLIDO);
        entra(7);
        tareas.poll().run();
        servicio.fueraDeZonaRestringida(vendedor);
        ejecutarTareas();
        avisosEnviados(1);
    }

    @Test
    void unTokenInvalidoSeBorraYNoSeReintenta() {
        responde(Resultado.TOKEN_INVALIDO);
        entra(7);
        ejecutarTareas();
        avisosEnviados(1);
        verify(vendedorRepo).borrarFcmToken(1, "token");
        verify(vendedorRepo, never()).marcarAvisoZona(anyInt(), anyInt());
    }

    @Test
    void sinTelefonoRegistradoSeAvisaCuandoLoRegistre() {
        vendedor.setFcmToken(null);
        entra(7);
        ejecutarTareas();
        verifyNoInteractions(fcm);

        vendedor.setFcmToken("token");
        entra(7);
        ejecutarTareas();
        avisosEnviados(1);
    }
}
