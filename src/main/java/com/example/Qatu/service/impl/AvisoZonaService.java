package com.example.Qatu.service.impl;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.example.Qatu.models.Vendedor;
import com.example.Qatu.models.Zona;
import com.example.Qatu.repository.VendedorRepo;
import com.example.Qatu.repository.ZonaRepo;
import com.example.Qatu.service.impl.FcmService.Resultado;
import com.example.Qatu.util.GeoUtils;

import lombok.extern.slf4j.Slf4j;

/**
 * Avisa al vendedor que entra en una zona restringida: una vez por entrada, no en cada
 * actualización de ubicación. Solo cuenta como avisado cuando Firebase acepta el mensaje.
 */
@Service
@Slf4j
public class AvisoZonaService {

    // Salir y volver antes de este tiempo no repite el aviso: el GPS oscila en el borde
    static final Duration MARGEN_SALIDA = Duration.ofMinutes(5);

    // Esperas antes de reintentar. Después se intenta de nuevo con la siguiente ubicación
    private static final List<Duration> REINTENTOS = List.of(
            Duration.ofSeconds(10), Duration.ofSeconds(60));

    private final VendedorRepo vendedorRepo;
    private final ZonaRepo zonaRepo;
    private final FcmService fcmService;
    private final TaskScheduler scheduler;

    // Vendedor → zona cuyo aviso se está enviando
    private final Map<Integer, Integer> enCurso = new ConcurrentHashMap<>();

    public AvisoZonaService(VendedorRepo vendedorRepo, ZonaRepo zonaRepo, FcmService fcmService,
            @Qualifier("avisosScheduler") TaskScheduler scheduler) {
        this.vendedorRepo = vendedorRepo;
        this.zonaRepo = zonaRepo;
        this.fcmService = fcmService;
        this.scheduler = scheduler;
    }

    public void entrarEnZonaRestringida(Vendedor vendedor, Integer zonaId, double lat, double lng) {
        Integer vendedorId = vendedor.getId();
        if (yaAvisado(vendedor, zonaId)) {
            if (vendedor.getAvisoZonaSalida() != null) {
                vendedorRepo.marcarAvisoZona(vendedorId, zonaId);
            }
            return;
        }
        if (vendedor.getFcmToken() == null) {
            log.debug("Vendedor {} en zona restringida, sin teléfono registrado para avisarle",
                    vendedorId);
            return;
        }
        // Se envía al confirmar la ubicación, sin retener la conexión a la base
        alConfirmar(() -> {
            if (!zonaId.equals(enCurso.put(vendedorId, zonaId))) {
                scheduler.schedule(() -> enviar(vendedorId, zonaId, lat, lng, 0), Instant.now());
            }
        });
    }

    public void fueraDeZonaRestringida(Vendedor vendedor) {
        enCurso.remove(vendedor.getId());
        if (vendedor.getAvisoZonaId() != null && vendedor.getAvisoZonaSalida() == null) {
            vendedorRepo.marcarSalidaZona(vendedor.getId(), LocalDateTime.now());
        }
    }

    private void enviar(Integer vendedorId, Integer zonaId, double lat, double lng, int intento) {
        boolean reintentar = false;
        try {
            // Se vuelve a leer: pudo salir de la zona o recibir el aviso mientras tanto
            Vendedor vendedor = vendedorRepo.findById(vendedorId).orElse(null);
            if (!zonaId.equals(enCurso.get(vendedorId)) || vendedor == null
                    || vendedor.getFcmToken() == null || yaAvisado(vendedor, zonaId)) {
                return;
            }
            Resultado resultado = notificar(vendedor.getFcmToken(), lat, lng);
            if (resultado == Resultado.ENVIADO) {
                vendedorRepo.marcarAvisoZona(vendedorId, zonaId);
                log.info("Vendedor {} avisado de la zona restringida {}", vendedorId, zonaId);
            } else if (resultado == Resultado.TOKEN_INVALIDO) {
                vendedorRepo.borrarFcmToken(vendedorId, vendedor.getFcmToken());
                log.warn("Vendedor {}: su teléfono ya no recibe avisos; debe abrir la app", vendedorId);
            } else {
                reintentar = intento < REINTENTOS.size();
            }
        } catch (RuntimeException e) {
            log.error("No se pudo avisar al vendedor {}", vendedorId, e);
            reintentar = intento < REINTENTOS.size();
        } finally {
            if (reintentar) {
                scheduler.schedule(() -> enviar(vendedorId, zonaId, lat, lng, intento + 1),
                        Instant.now().plus(REINTENTOS.get(intento)));
            } else {
                enCurso.remove(vendedorId, zonaId);
            }
        }
    }

    private Resultado notificar(String token, double lat, double lng) {
        String titulo = "Zona restringida";
        String cuerpo = "Estás en una zona donde no está permitido vender. ";
        List<Zona> disponibles = zonaRepo.findZonasReasignacionDisponibles(lat, lng);
        if (disponibles.isEmpty()) {
            return fcmService.enviarNotificacion(
                    token, titulo, cuerpo + "Por favor reubícate.", "ZONA_RESTRINGIDA");
        }
        Zona alternativa = disponibles.get(0);
        double[] destino = GeoUtils.calcularCentroide(alternativa.getGeometria());
        return fcmService.enviarNotificacionConRuta(token, titulo,
                cuerpo + "Te sugerimos moverte a: " + alternativa.getNombre(),
                destino[0], destino[1]);
    }

    private boolean yaAvisado(Vendedor vendedor, Integer zonaId) {
        return zonaId.equals(vendedor.getAvisoZonaId())
                && (vendedor.getAvisoZonaSalida() == null || vendedor.getAvisoZonaSalida()
                        .isAfter(LocalDateTime.now().minus(MARGEN_SALIDA)));
    }

    private void alConfirmar(Runnable accion) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            accion.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                accion.run();
            }
        });
    }
}
