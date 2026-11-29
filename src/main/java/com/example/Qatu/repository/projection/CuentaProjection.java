package com.example.Qatu.repository.projection;

// Lo mínimo para autenticar una cuenta
public interface CuentaProjection {
    Integer getId();
    String getNombre();
    String getEmail();
    String getPassword();
}
