package com.example.Qatu.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.example.Qatu.config.LimiteIntentosConfig;
import com.example.Qatu.exception.TooManyAttemptsException;

// Limita los intentos de inicio de sesión, registro y recuperación de contraseña.
// Guarda los conteos en memoria: se pierden al reiniciar y no se comparten
// entre varias instancias del backend.
@Component
public class LimitadorIntentos {

    private record Conteo(int intentos, Instant vence) {
    }

    private final Map<String, Conteo> conteos = new ConcurrentHashMap<>();
    private final LimiteIntentosConfig config;
    private final Clock reloj;

    @Autowired
    public LimitadorIntentos(LimiteIntentosConfig config) {
        this(config, Clock.systemUTC());
    }

    LimitadorIntentos(LimiteIntentosConfig config, Clock reloj) {
        this.config = config;
        this.reloj = reloj;
    }

    // Se cuenta antes de comprobar la contraseña, para que muchas peticiones
    // simultáneas no superen el límite
    public void iniciarLogin(String ip, String email) {
        contar(claveIp(ip), config.getLoginPorIp(), config.getVentanaLogin());
        contar(claveCuenta(ip, email), config.getLoginPorCuenta(), config.getVentanaLogin());
    }

    // Solo cuentan los fallos: un inicio correcto reinicia el conteo de la cuenta
    public void loginCorrecto(String ip, String email) {
        descontar(claveIp(ip));
        conteos.remove(claveCuenta(ip, email));
    }

    // Un error del servidor no es un fallo del usuario
    public void descartarLogin(String ip, String email) {
        descontar(claveIp(ip));
        descontar(claveCuenta(ip, email));
    }

    public void iniciarRegistro(String ip) {
        contar("registro:" + ip, config.getRegistroPorIp(), config.getVentanaRegistro());
    }

    // Cuenta también los correos sin cuenta: el límite no revela cuáles existen
    public void iniciarRecuperacion(String ip, String email) {
        contar("recuperar:" + ip, config.getRecuperacionPorIp(), config.getVentanaRecuperacion());
        contar("recuperar-cuenta:" + normalizar(email),
                config.getRecuperacionPorCuenta(), config.getVentanaRecuperacion());
    }

    public void iniciarCodigo(String ip) {
        contar("codigo:" + ip, config.getCodigoPorIp(), config.getVentanaCodigo());
    }

    // Solo cuentan los códigos equivocados
    public void codigoCorrecto(String ip) {
        descontar("codigo:" + ip);
    }

    public void iniciarVerificacionDni(String rol, Integer cuentaId) {
        contar("dni:" + rol + ":" + cuentaId,
                config.getVerificacionDniPorCuenta(), config.getVentanaVerificacionDni());
    }

    @Scheduled(fixedDelay = 300000)
    public void borrarVencidos() {
        Instant ahora = reloj.instant();
        conteos.values().removeIf(c -> !ahora.isBefore(c.vence()));
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void contar(String clave, int maximo, Duration ventana) {
        Instant ahora = reloj.instant();
        Conteo actual = conteos.compute(clave, (k, c) -> {
            if (c == null || !ahora.isBefore(c.vence())) {
                return new Conteo(1, ahora.plus(ventana));
            }
            // Los intentos rechazados no alargan la espera
            return c.intentos() > maximo ? c : new Conteo(c.intentos() + 1, c.vence());
        });
        if (actual.intentos() > maximo) {
            throw new TooManyAttemptsException(Duration.between(ahora, actual.vence()));
        }
    }

    private void descontar(String clave) {
        conteos.computeIfPresent(clave, (k, c) ->
                c.intentos() <= 1 ? null : new Conteo(c.intentos() - 1, c.vence()));
    }

    private String claveIp(String ip) {
        return "login:" + ip;
    }

    private String claveCuenta(String ip, String email) {
        return "login:" + ip + ":" + normalizar(email);
    }

    private String normalizar(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
