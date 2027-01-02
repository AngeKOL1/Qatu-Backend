package com.example.Qatu.models;

import java.time.LocalDateTime;

import com.example.Qatu.models.enums.EstadoVerificacionDni;
import com.example.Qatu.models.enums.RolCuenta;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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
@Table(name = "verificaciones_dni")
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class VerificacionDni {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Integer id;

    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private RolCuenta rol;
    @Column(nullable = false)
    private Integer cuentaId;

    // Con este dato se lee el resultado en RENIEC: nunca sale del backend
    @Column(nullable = false, unique = true, length = 100)
    @ToString.Exclude
    private String transaccionId;
    // Valor único que el teléfono debe firmar: impide reutilizar una respuesta anterior
    @Column(nullable = false, length = 64)
    @ToString.Exclude
    private String nonce;
    @Column(nullable = false, length = 100)
    private String datosPedidos;

    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private EstadoVerificacionDni estado;
    @Column(nullable = false)
    private LocalDateTime creadoEn;
    @Column(nullable = false)
    private LocalDateTime venceEn;
    private LocalDateTime resueltoEn;

    @Column(columnDefinition = "text")
    @ToString.Exclude
    private String firma;
}
