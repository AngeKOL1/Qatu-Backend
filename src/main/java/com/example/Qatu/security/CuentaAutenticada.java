package com.example.Qatu.security;

import java.time.Instant;

// Cuenta validada a partir de un token, con la fecha en que ese token vence
public record CuentaAutenticada(CustomUserDetails usuario, Instant vence) {

    public boolean estaVencida() {
        return !Instant.now().isBefore(vence);
    }
}
