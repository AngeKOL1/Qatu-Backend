package com.example.Qatu.security.websocket;

import java.util.Set;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import com.example.Qatu.exception.UserDisabledException;
import com.example.Qatu.security.CuentaAutenticada;
import com.example.Qatu.security.JwtAuthenticator;

import lombok.RequiredArgsConstructor;

// Revisa todo lo que envían los clientes. Solo pueden conectarse con un token
// y escuchar los canales del mapa: lo que no se permite aquí, se rechaza.
@Component
@RequiredArgsConstructor
public class StompSeguridadInterceptor implements ChannelInterceptor {

    // Nombres exactos: los comodines como /topic/** no coinciden
    private static final Set<String> CANALES = Set.of(
            "/topic/mapa/ubicaciones",
            "/topic/mapa/congestion",
            "/topic/mapa/zonas");

    private final JwtAuthenticator jwtAuthenticator;
    private final SesionesWebSocket sesiones;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor stomp =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (stomp == null) {
            throw new AccesoStompException("Operación no permitida");
        }

        StompCommand comando = stomp.getCommand();
        if (comando == null) {
            // Los latidos que mantienen viva la conexión no tienen comando
            if (stomp.getMessageType() != SimpMessageType.HEARTBEAT) {
                throw new AccesoStompException("Operación no permitida");
            }
            return message;
        }

        switch (comando) {
            case CONNECT, STOMP -> conectar(stomp);
            case SUBSCRIBE -> suscribir(stomp);
            case UNSUBSCRIBE, DISCONNECT -> {
                // Siempre se permite dejar de escuchar o salir
            }
            // Incluye SEND: los eventos del mapa solo los envía el servidor
            default -> throw new AccesoStompException("Operación no permitida");
        }
        return message;
    }

    // Solo cuenta el token del CONNECT, no el que pudiera llegar al abrir la conexión
    private void conectar(StompHeaderAccessor stomp) {
        CuentaAutenticada cuenta;
        try {
            cuenta = jwtAuthenticator
                    .autenticar(stomp.getFirstNativeHeader("Authorization"))
                    .orElseThrow(() -> new AccesoStompException("Token inválido o vencido"));
        } catch (UserDisabledException e) {
            throw new AccesoStompException(e.getMessage());
        }

        if (!sesiones.registrar(stomp.getSessionId(), cuenta)) {
            throw new AccesoStompException("Operación no permitida");
        }
    }

    private void suscribir(StompHeaderAccessor stomp) {
        if (!sesiones.estaAutenticada(stomp.getSessionId())) {
            throw new AccesoStompException("Token inválido o vencido");
        }
        if (stomp.getDestination() == null || !CANALES.contains(stomp.getDestination())) {
            throw new AccesoStompException("Canal no permitido");
        }
    }
}
