package com.example.Qatu.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import tools.jackson.databind.cfg.EnumFeature;

@Configuration
public class JacksonConfig {

    // Los enums se aceptan solo por nombre: {"nuevoEstado": 1} ya no equivale a ACTIVO
    @Bean
    public JsonMapperBuilderCustomizer enumsSoloPorNombre() {
        return builder -> builder.enable(EnumFeature.FAIL_ON_NUMBERS_FOR_ENUMS);
    }
}
