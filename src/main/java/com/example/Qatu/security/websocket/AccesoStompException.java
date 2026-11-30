package com.example.Qatu.security.websocket;

// Su mensaje se envía al cliente: no debe incluir detalles internos
public class AccesoStompException extends RuntimeException {
    public AccesoStompException(String message) {
        super(message);
    }
}
