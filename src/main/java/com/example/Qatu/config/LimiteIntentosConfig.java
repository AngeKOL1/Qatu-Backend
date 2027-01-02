package com.example.Qatu.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Data;

@Data
@Component
@ConfigurationProperties(prefix = "qatu.intentos")
public class LimiteIntentosConfig {

    // Fallos de inicio de sesión para una misma cuenta desde una misma IP
    private int loginPorCuenta = 5;

    // Fallos desde una IP con cualquier cuenta. Es más alto porque varias
    // personas pueden compartir IP (wifi, red móvil o Docker)
    private int loginPorIp = 50;

    private Duration ventanaLogin = Duration.ofMinutes(15);

    private int registroPorIp = 30;
    private Duration ventanaRegistro = Duration.ofHours(1);

    // Correos con código que puede pedir una cuenta, desde cualquier IP
    private int recuperacionPorCuenta = 3;
    private int recuperacionPorIp = 20;
    private Duration ventanaRecuperacion = Duration.ofHours(1);

    // Códigos equivocados desde una IP. Cada código admite además 5 intentos
    private int codigoPorIp = 30;
    private Duration ventanaCodigo = Duration.ofMinutes(15);

    // Verificaciones de DNI que puede iniciar una cuenta
    private int verificacionDniPorCuenta = 10;
    private Duration ventanaVerificacionDni = Duration.ofHours(1);
}
