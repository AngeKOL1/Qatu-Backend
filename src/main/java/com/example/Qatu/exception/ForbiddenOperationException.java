package com.example.Qatu.exception;

// El recurso existe, pero pertenece a otra cuenta
public class ForbiddenOperationException extends RuntimeException {
    public ForbiddenOperationException(String message) {
        super(message);
    }
}
