package com.example.Qatu.security.websocket;

import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.StompSubProtocolErrorHandler;

// Responde con un ERROR de STOMP sin detalles internos. Después, Spring cierra la conexión.
@Component
public class StompErrorHandler extends StompSubProtocolErrorHandler {

    private static final byte[] SIN_CONTENIDO = new byte[0];

    @Override
    protected Message<byte[]> handleInternal(
            StompHeaderAccessor error, byte[] contenido,
            Throwable causa, StompHeaderAccessor cliente) {

        error.setMessage(mensajeSeguro(causa));
        return super.handleInternal(error, SIN_CONTENIDO, causa, cliente);
    }

    // Spring envuelve la excepción original, así que se busca entre las causas
    private String mensajeSeguro(Throwable error) {
        for (Throwable causa = error; causa != null; causa = causa.getCause()) {
            if (causa instanceof AccesoStompException) {
                return causa.getMessage();
            }
        }
        return "No se pudo procesar el mensaje";
    }
}
