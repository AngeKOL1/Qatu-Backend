package com.example.Qatu.models;

import java.time.LocalDateTime;

import com.example.Qatu.models.enums.RolCuenta;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "codigos_recuperacion")
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class CodigoRecuperacion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Integer id;

    // La cuenta puede estar en cualquiera de las tres tablas
    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private RolCuenta rol;
    @Column(nullable = false)
    private Integer cuentaId;

    @Column(nullable = false)
    @ToString.Exclude
    private String codigoHash;
    @Column(nullable = false)
    private Integer intentos;
    @Column(nullable = false)
    private LocalDateTime creadoEn;
    @Column(nullable = false)
    private LocalDateTime venceEn;
    private LocalDateTime usadoEn;

    // Quién lo generó desde el panel; null si se envió por correo
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "administrador_id")
    private Administrador administrador;
}
