package com.example.Qatu.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Data;

// Servicio de RENIEC que verifica el DNI digital (DNId). No usa clave
@Data
@Component
@ConfigurationProperties(prefix = "qatu.dni-digital")
public class DniDigitalConfig {

    private String url = "https://verify.inji-reniec.com/v1/verify";
    private String clienteId = "did:web:verify.inji-reniec.com:v1:verify";

    // Quién debe firmar el DNI digital (campo "iss"). Vacío: la verificación está apagada.
    // El servicio valida la firma de cualquier emisor, así que hay que exigir el de RENIEC
    private String emisor = "";
    private String tipoCredencial = "DniPeruanoCredential";

    private Duration esperaConexion = Duration.ofSeconds(5);
    private Duration esperaRespuesta = Duration.ofSeconds(15);

    public boolean estaConfigurado() {
        return emisor != null && !emisor.isBlank();
    }
}
