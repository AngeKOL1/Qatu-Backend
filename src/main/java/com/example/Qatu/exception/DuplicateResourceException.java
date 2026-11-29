package com.example.Qatu.exception;

// Dato único ya registrado (email, DNI o teléfono) → 409
public class DuplicateResourceException extends IllegalArgumentException {
    public DuplicateResourceException(String message) {
        super(message);
    }
}
