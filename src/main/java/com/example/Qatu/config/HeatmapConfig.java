package com.example.Qatu.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import lombok.Data;

// Los umbrales se guardan en la base: ver UmbralHeatmap
@Data
@Component
@ConfigurationProperties(prefix = "qatu.heatmap")
public class HeatmapConfig {
    private int radioMetros = 100;
}
