package com.example.Qatu.config;

import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.fasterxml.jackson.databind.DeserializationFeature;

@Configuration
public class JacksonConfig {

    // Los enums se aceptan solo por nombre: {"nuevoEstado": 1} ya no equivale a ACTIVO
    @Bean
    public Jackson2ObjectMapperBuilderCustomizer enumsSoloPorNombre() {
        return builder -> builder.featuresToEnable(
                DeserializationFeature.FAIL_ON_NUMBERS_FOR_ENUMS);
    }
}
