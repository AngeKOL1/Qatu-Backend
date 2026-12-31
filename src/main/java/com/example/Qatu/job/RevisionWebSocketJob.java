package com.example.Qatu.job;

import java.util.HashMap;
import java.util.Map;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.example.Qatu.security.CuentaAutenticada;
import com.example.Qatu.security.CustomUserDetails;
import com.example.Qatu.security.JwtAuthenticator;
import com.example.Qatu.security.websocket.SesionesWebSocket;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// El token solo se valida al conectarse. Esta revisión cierra las conexiones
// cuyo token venció o cuya cuenta se bloqueó, se eliminó o cambió de contraseña después.
@Component
@RequiredArgsConstructor
@Slf4j
public class RevisionWebSocketJob {

    private final SesionesWebSocket sesiones;
    private final JwtAuthenticator jwtAuthenticator;

    // Se ejecuta cada minuto
    @Scheduled(initialDelay = 60000, fixedDelay = 60000)
    public void cerrarSesionesInvalidas() {
        // Una sola consulta por cuenta, aunque tenga varias conexiones
        Map<String, Boolean> revisadas = new HashMap<>();

        sesiones.obtenerAutenticadas().forEach((sesionId, cuenta) -> {
            try {
                if (cuenta.estaVencida() || !sigueHabilitada(cuenta, revisadas)) {
                    sesiones.cerrar(sesionId);
                    log.debug("WS → conexión cerrada: token vencido o cuenta no habilitada");
                }
            } catch (RuntimeException e) {
                // Un fallo de la base no debe impedir que se revisen las demás
                log.warn("No se pudo revisar la conexión WebSocket {}", sesionId, e);
            }
        });
    }

    private boolean sigueHabilitada(CuentaAutenticada cuenta, Map<String, Boolean> revisadas) {
        CustomUserDetails usuario = cuenta.usuario();
        String clave = usuario.getRol() + ":" + usuario.getId() + ":" + usuario.getUsername()
                + ":" + usuario.getHuellaPassword();
        return revisadas.computeIfAbsent(
                clave, k -> jwtAuthenticator.sigueHabilitada(usuario));
    }
}
