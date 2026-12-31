package com.example.Qatu.exception;

// Dato único ya registrado (email, DNI o teléfono) → 409
public class DuplicateResourceException extends IllegalArgumentException {

    // No dice cuál dato se repite: así nadie averigua quién tiene cuenta en Qatu
    public static final String REGISTRO =
            "No se pudo completar el registro: el email, el DNI o el teléfono ya está en uso";

    public DuplicateResourceException(String message) {
        super(message);
    }
}
