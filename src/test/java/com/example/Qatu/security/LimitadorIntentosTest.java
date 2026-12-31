package com.example.Qatu.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.example.Qatu.config.LimiteIntentosConfig;
import com.example.Qatu.exception.TooManyAttemptsException;

class LimitadorIntentosTest {

    private static final String IP = "10.0.0.1";
    private static final String EMAIL = "ana@email.com";

    private Instant ahora = Instant.parse("2026-01-01T00:00:00Z");
    private final LimiteIntentosConfig config = new LimiteIntentosConfig();
    private final LimitadorIntentos limitador = new LimitadorIntentos(config, new Clock() {
        public ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(ZoneId zona) { return this; }
        public Instant instant() { return ahora; }
    });

    private void fallar(int veces, String ip, String email) {
        for (int i = 0; i < veces; i++) {
            limitador.iniciarLogin(ip, email);
        }
    }

    @Test
    @DisplayName("Bloquea la cuenta al sexto fallo, sin distinguir mayúsculas")
    void bloqueaCuenta() {
        fallar(5, IP, EMAIL);
        TooManyAttemptsException ex = assertThrows(TooManyAttemptsException.class,
                () -> limitador.iniciarLogin(IP, "ANA@email.com"));
        assertEquals(Duration.ofMinutes(15), ex.getEspera());
    }

    @Test
    @DisplayName("No bloquea a otras cuentas ni a la misma cuenta desde otra IP")
    void noAfectaAOtros() {
        fallar(5, IP, EMAIL);
        assertDoesNotThrow(() -> limitador.iniciarLogin(IP, "luis@email.com"));
        assertDoesNotThrow(() -> limitador.iniciarLogin("10.0.0.2", EMAIL));
    }

    @Test
    @DisplayName("Permite volver a intentar cuando termina la espera, aunque se insista")
    void terminaLaEspera() {
        fallar(5, IP, EMAIL);
        ahora = ahora.plus(Duration.ofMinutes(14));
        assertThrows(TooManyAttemptsException.class, () -> limitador.iniciarLogin(IP, EMAIL));
        ahora = ahora.plus(Duration.ofMinutes(1));
        assertDoesNotThrow(() -> limitador.iniciarLogin(IP, EMAIL));
    }

    @Test
    @DisplayName("Los inicios correctos y los errores del servidor no cuentan")
    void soloCuentanLosFallos() {
        for (int i = 0; i < 100; i++) {
            limitador.iniciarLogin(IP, EMAIL);
            limitador.loginCorrecto(IP, EMAIL);
            limitador.iniciarLogin(IP, EMAIL);
            limitador.descartarLogin(IP, EMAIL);
        }
        assertDoesNotThrow(() -> fallar(5, IP, EMAIL));
    }

    @Test
    @DisplayName("Limita los fallos de una IP que prueba muchas cuentas")
    void bloqueaIp() {
        for (int i = 0; i < 50; i++) {
            limitador.iniciarLogin(IP, "cuenta" + i + "@email.com");
        }
        assertThrows(TooManyAttemptsException.class, () -> limitador.iniciarLogin(IP, EMAIL));
    }

    @Test
    @DisplayName("Limita los registros por IP")
    void bloqueaRegistro() {
        for (int i = 0; i < 30; i++) {
            limitador.iniciarRegistro(IP);
        }
        assertThrows(TooManyAttemptsException.class, () -> limitador.iniciarRegistro(IP));
        assertDoesNotThrow(() -> limitador.iniciarRegistro("10.0.0.2"));
    }
}
