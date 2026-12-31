package com.example.Qatu.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.cfg.EnumFeature;

@Configuration
public class JacksonConfig {

    // Cada campo se acepta solo con su tipo:
    // - los enums por nombre: {"nuevoEstado": 1} no equivale a ACTIVO
    // - los enteros sin decimales: 5.7 no se convierte en 5
    // - los números y booleanos sin comillas: "5" no se convierte en 5
    @Bean
    public JsonMapperBuilderCustomizer tiposEstrictos() {
        return builder -> builder
                .enable(EnumFeature.FAIL_ON_NUMBERS_FOR_ENUMS)
                .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS);
    }
}
