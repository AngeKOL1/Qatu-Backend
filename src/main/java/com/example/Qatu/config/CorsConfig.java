package com.example.Qatu.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Data;

// Orígenes web que pueden usar la API y el WebSocket.
// En producción: QATU_CORS_ORIGENES=https://panel.midominio.com
@Data
@Component
@ConfigurationProperties(prefix = "qatu.cors")
public class CorsConfig {

    private List<String> origenes = List.of(
            "http://localhost:5173",  // panel web React
            "http://localhost:3000");
}
