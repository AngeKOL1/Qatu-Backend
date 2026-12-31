package com.example.Qatu.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.example.Qatu.service.impl.FcmService;
import com.google.firebase.FirebaseApp;

class FcmServiceTest {

    private final FcmService fcmService = new FcmService();

    // Un error aquí anularía la transacción que actualiza la ubicación
    @Test
    @DisplayName("Con Firebase desactivado, notificar no lanza errores")
    void firebaseDesactivado() {
        assertTrue(FirebaseApp.getApps().isEmpty());

        assertDoesNotThrow(() -> fcmService.enviarNotificacion(
                "token", "Título", "Cuerpo", "ZONA_RESTRINGIDA"));
        assertDoesNotThrow(() -> fcmService.enviarNotificacionConRuta(
                "token", "Título", "Cuerpo", -7.16, -78.50));
    }
}
