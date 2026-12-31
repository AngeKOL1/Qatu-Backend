package com.example.Qatu.exception;

import java.time.Duration;

import lombok.Getter;

@Getter
public class TooManyAttemptsException extends RuntimeException {

    private final Duration espera;

    public TooManyAttemptsException(Duration espera) {
        super("Demasiados intentos. Inténtalo de nuevo más tarde");
        this.espera = espera;
    }
}
