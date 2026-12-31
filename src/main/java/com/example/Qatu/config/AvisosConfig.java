package com.example.Qatu.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration
public class AvisosConfig {

    // Hilos propios: un envío lento a Firebase no retrasa las tareas programadas.
    // No es candidato por defecto, para que Spring conserve el suyo
    @Bean(defaultCandidate = false)
    ThreadPoolTaskScheduler avisosScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(4);
        scheduler.setThreadNamePrefix("avisos-");
        return scheduler;
    }
}
