package com.example.Qatu.models;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

// Tabla de una sola fila, creada por la migración V5
@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "umbral_heatmap")
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class UmbralHeatmap {

    public static final int ID = 1;

    @Id
    @EqualsAndHashCode.Include
    private Integer id;
    @Column(nullable = false)
    private Integer umbralRojo;
    @Column(nullable = false)
    private Integer umbralAmarillo;

    // Último cambio desde el panel; null mientras tenga los valores iniciales
    private LocalDateTime actualizadoEn;
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "administrador_id")
    private Administrador administrador;
}
