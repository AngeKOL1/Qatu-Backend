package com.example.Qatu.models;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.example.Qatu.models.enums.EstadoObservador;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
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
@Table(name = "usuarios_observadores")
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class UsuarioObservador {
    @Id
    @EqualsAndHashCode.Include
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column(nullable = false, length = 100)
    private String nombre;
    @Column(length = 8, nullable = false, unique = true)
    private String dni;
    @Column(length = 100, unique = true, nullable = false)
    private String email;
    @Column(length = 20, nullable = false, unique = true)
    private String telefono;
    @Column(nullable = false)
    @ToString.Exclude
    private String password;
    @Column(length = 20, nullable = false)
    @Enumerated(EnumType.STRING)
    private EstadoObservador estado;
    @Column(nullable = false, updatable = false)
    private LocalDate fechaRegistro;
    @Column(nullable = true)
    private LocalDate fechaUltimaActividad;

    // Cuándo confirmó RENIEC el DNI. Solo lo cambia VerificacionDniService
    @Column(insertable = false, updatable = false)
    private LocalDateTime dniVerificadoEn;

    @PrePersist
    public void prePersist() {
        this.fechaRegistro = LocalDate.now();
        this.estado = EstadoObservador.ACTIVO;
    }
}
